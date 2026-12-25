"""Exercise discovery, reconnect, radio, area changes and same-cell respawn inside a private CI display."""
import base64
import json
import os
from pathlib import Path
import select
import socket
import struct
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[1]
LOCAL = '127.0.0.1'
SAMPLE = base64.b64decode((ROOT / 'Assets/Demo/LONDON.txt').read_text())
SCREENS = ROOT / 'screens'


def packet(kind, payload=b''):
    return struct.pack('<IB', len(payload), kind) + payload


def read_frame(stream):
    length, kind = struct.unpack('<IB', stream.read(5))
    assert length < 65536
    return kind, stream.read(length)


def click(window, x, y):
    subprocess.run(['xdotool', 'mousemove', '--window', window, str(x), str(y), 'click', '1'], check=True)


def first_station_id():
    # The sample uses a type 7 array for Radio. Use its first child, never the row index.
    start = SAMPLE.index(b'Radio\0')
    reference = SAMPLE[start-4:start]
    pos = SAMPLE.index(b'\x07' + reference + b'\x02\x00')
    return struct.unpack_from('<I', SAMPLE, pos + 7)[0]


def check_map(client, stream, window):
    def field(name):
        return struct.unpack_from('<I', SAMPLE, SAMPLE.index(name.encode() + b'\0') - 4)[0]

    def capture(name):
        time.sleep(.7)
        subprocess.run(['import','-window',window,SCREENS/(name+'.png')],check=True)

    def request():
        while True:
            kind, body = read_frame(stream)
            if kind == 0:
                continue
            assert kind == 5, kind
            cmd = json.loads(body)
            assert cmd['type'] == 13 and cmd['args'] == [], cmd
            return cmd['id']

    def quiet(duration):
        end = time.monotonic() + duration
        while time.monotonic() < end and select.select([client], [], [], max(0, end-time.monotonic()))[0]:
            kind, body = read_frame(stream)
            assert kind == 0, ('Unexpected request', kind, body)

    # Synthetic tiles use the same frame as the demo grid, with different patterns.
    def tile(index):
        pixels = bytes(175 if (x + index*y) % 12 == 0 else 24 for y in range(60) for x in range(160))
        return packet(4, struct.pack('<ii6f', 160, 60, 0, 600, 1600, 600, 0, 0) + pixels)

    def flags(dead, loading):
        return b''.join(struct.pack('<BI?', 0, n, v) for n,v in [(91001,dead),(91002,loading)])

    # Only the first LOCAL selection is a click. Every subsequent request must be automatic.
    click(window, 265, 728)
    capture("map-before-local")
    click(window, 120, 195)
    first = request()
    client.sendall(tile(1))
    capture('map-initial')

    change = struct.pack('<BI', 6, field('CurrCell')) + b'Canal walkway\0'
    client.sendall(packet(3, change) + tile(1))  # Old reply immediately after a zone change.
    second = request()
    assert first != second
    client.sendall(tile(2))
    capture('map-zone')
    status = struct.pack('<BIH', 8, field('Status'), 2)
    status += struct.pack('<I', 91001) + b'IsPlayerDead\0'
    status += struct.pack('<I', 91002) + b'IsLoading\0\0\0'
    client.sendall(packet(3, status + flags(True, False)) + tile(2))
    capture('map-death')
    quiet(.5)
    client.sendall(packet(3, flags(False, True)))
    quiet(.8)
    client.sendall(packet(3, flags(False, False)))
    third = request()  # Drop the first request to exercise the timed retry.
    fourth = request()
    assert third != fourth
    client.sendall(tile(3))
    capture('map-respawn')
    quiet(4.1)
    print('Local map auto-refresh passed for a new area, same-cell respawn and one dropped request.')


def check(udp, tcp):
    probe, address = udp.recvfrom(1024)
    assert json.loads(probe)['cmd'] == 'autodiscover'
    udp.sendto(b'{"MachineType":"PC","IsBusy":false}\x00', address)
    for attempt in range(2):
        client, peer = tcp.accept()
        assert peer[0] == LOCAL
        with client, client.makefile('rb') as stream:
            client.settimeout(30)
            client.sendall(packet(0))
            assert read_frame(stream) == (0, b'')
            client.sendall(packet(1, b'{"lang":"en","version":"simulation"}'))
            update = packet(3, SAMPLE)
            client.sendall(update[:13])
            time.sleep(.05)
            client.sendall(update[13:])
            if attempt == 0:
                time.sleep(.65)
                continue
            # No second UDP reply. The app has to recover using the last game PC.
            window = subprocess.check_output(['xdotool','search','--sync','--onlyvisible','--name',
                                             '^Fallout Companion$'], timeout=25, text=True).splitlines()[0]
            subprocess.run(['xdotool','windowmove',window,'0','0','windowsize',window,'1060','765'],check=True)
            time.sleep(4)
            # Exercise the map before a radio confirmation adds a line above the controls.
            SCREENS.mkdir(exist_ok=True)
            check_map(client, stream, window)
            click(window, 617, 728)
            time.sleep(1)
            subprocess.run(['import','-window',window,SCREENS/'simulated-game.png'],check=True)
            click(window, 665, 255)
            kind, body = read_frame(stream)
            while kind == 0:
                kind, body = read_frame(stream)
            assert kind == 5
            command = json.loads(body)
            assert command['type'] == 12 and command['args'] == [first_station_id()], command
            client.sendall(packet(6, json.dumps({'id':command['id'],'success':True}).encode()))
            time.sleep(.5)
            assert (Path(os.environ['XDG_DATA_HOME'])/'fallout-companion/world-LONDON.json').is_file()
            print('AppImage discovered the simulated game, reconnected, saved a snapshot and sent the correct station ID.')


if __name__ == '__main__':
    assert os.environ.get('GITHUB_ACTIONS') == 'true', 'Run only on an isolated CI runner'
    os.environ.update(SKIKO_RENDER_API='SOFTWARE', APPIMAGE_EXTRACT_AND_RUN='1',
                      XDG_DATA_HOME=os.environ['RUNNER_TEMP']+'/link-data')
    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as udp, socket.socket() as tcp:
        udp.bind((LOCAL, 28000))
        tcp.bind((LOCAL, 27000))
        udp.settimeout(45)
        tcp.settimeout(15)
        tcp.listen()
        proc = subprocess.Popen([sys.argv[1]], start_new_session=True)
        try:
            check(udp, tcp)
        finally:
            if proc.poll() is None:
                os.killpg(proc.pid, 15)
            proc.wait(timeout=15)
