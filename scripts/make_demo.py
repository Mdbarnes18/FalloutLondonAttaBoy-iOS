"""Create deterministic read-only worlds through the same type-3 decoder used in live mode."""
from pathlib import Path
from struct import pack
import base64

def sample(london):
    station = "British Broadcast" if london else "Diamond City Radio"
    gun = "Service Rifle" if london else "10mm Pistol"
    town = "Thameshaven" if london else "Sanctuary Hills"
    world = {
        "PlayerInfo": {"PlayerName":"Riley" if london else "Morgan","CurrHP":82,"MaxHP":100,"CurrAP":76,"MaxAP":100,"XPLevel":12,"XPProgressPct":0.62,
                       "CurrWeight":34.5,"MaxWeight":180,"PerkPoints":1,"Caps":356},
        "Status":{"Rads":12},
        "Special":[{"Value":v} for v in (5,7,6,4,8,6,5)],
        "Stats":{"HeadCondition":100,"TorsoCondition":94,"LArmCondition":70,"RArmCondition":100,
                 "LLegCondition":85,"RLegCondition":100,
                 "ActiveEffects":[{"Effects":[{"Name":"Endurance","IsActive":True,"Value":1}]}]},
        "Perks":[{"Name":"Medic","Rank":1,"MaxRank":4,"ListVisible":True,
                  "Perks":[{"Description":"Improves the effectiveness of healing items."}]}],
        "Inventory":{"Weapons":[{"Text":gun,"Count":1,"Weight":4.0,"Value":75,"EquipState":1,"Favorite":0,"Damage":18}],
                     "Apparel":[{"Text":"Leather coat" if london else "Vault suit","Count":1,"EquipState":1,
                                 "ItemCardInfoList":[{"Text":"$wt","Value":3.5},{"Text":"$val","Value":22},
                                                     {"Text":"A sturdy outfit.","ShowAsDescription":True}]}],
                     "InvComponents":[{"Text":"Cloth","Count":3}],
                     "Aid":[{"Text":"Stimpak","Count":6,"Weight":0.1,"Value":35},{"Text":"RadAway","Count":2,"Value":40}],
                     "Misc":[{"Text":"Bobby pin","Count":12}],
                     "Mods":[{"Text":"Standard receiver","Count":1,"Weight":0.5}],
                     "Junk":[{"Text":"Duct tape","Count":3,"Weight":0.1}],
                     "Ammo":[{"Text":".303" if london else "10mm","Count":86}]},
        "Radio":[{"Text":station,"Active":True,"Frequency":98.4,"InRange":True},
                 {"Text":"Emergency signal","Active":False,"Frequency":104.2,"InRange":False}],
        "Map":{"CurrCell":"Market Hall",
               "World":{"Player":{"X":-10240,"Y":-22000,"Rotation":34},
                        "Locations":[{"Name":town,"X":-45200,"Y":18500,"Visible":True,"Discovered":True},
                                     {"Name":"Water tower","X":35700,"Y":-56000,"Visible":True},
                                     {"Name":"Workshop","X":-70000,"Y":-53000,"Discovered":True,"ClearedStatus":True},
                                     {"Name":"Hidden","X":0,"Y":0,"Visible":False,"Discovered":False}],
                        "Quests":[{"Name":"Meet the guide","X":-10240,"Y":-22000}],
                        "Custom":{"Visible":True,"X":-10240,"Y":-22000}},
               "Local":{"Player":{"X":800,"Y":300,"Rotation":134},
                        "Extents":{"NWX":0,"NWY":600,"NEX":1600,"NEY":600,"SWX":0,"SWY":0},
                        "Doors":[{"Name":"Market exit","Visible":True,"X":1220,"Y":440},
                                 {"Name":"Hidden door","Visible":False,"X":400,"Y":100}],
                        "Quests":[{"Name":"Find a fuse","X":300,"Y":190}]}},
        "Quests":[{"Text":"First steps","Desc":"Reach "+town+".","Enabled":True,"Active":True,
                   "Objectives":[{"Text":"Locate the signal","Completed":True},{"Text":"Travel to "+town,"Active":True}]},
                  {"Text":"Power supply","Desc":"Bring the relay online.","Enabled":True,"Active":False,
                   "Objectives":[{"Text":"Find a fuse"}]}],
    }
    records = []
    def add(value):
        i=len(records)
        records.append(None)
        if isinstance(value,dict):
            body=pack("<H",len(value))+b"".join(pack("<I",add(v))+k.encode()+b"\0" for k,v in value.items())+b"\0\0"
            kind=8
        elif isinstance(value,list):
            kind,body=7,pack("<H",len(value))+b"".join(pack("<I",add(v)) for v in value)
        elif isinstance(value,bool): kind,body=0,pack("<B",value)
        elif isinstance(value,int): kind,body=3,pack("<i",value)
        elif isinstance(value,float): kind,body=5,pack("<f",value)
        else: kind,body=6,value.encode()+b"\0"
        records[i]=pack("<BI",kind,i)+body
        return i
    add(world)
    return base64.b64encode(b"".join(records)).decode()+"\n"

if __name__ == "__main__":
    for name in ["LONDON","COMMONWEALTH"]:
        path=Path(__file__).resolve().parents[1]/"Assets"/"Demo"/(name+".txt")
        path.parent.mkdir(exist_ok=True)
        path.write_text(sample(name=="LONDON"))
