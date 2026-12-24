package com.falloutlondon.companion

import android.content.*
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.*

private const val LAN = "android.permission.ACCESS_LOCAL_NETWORK"

class MainActivity : ComponentActivity() {
    private fun allowed() = Build.VERSION.SDK_INT < 37 || checkSelfPermission(LAN) == PackageManager.PERMISSION_GRANTED
    private var granted by mutableStateOf(false)
    override fun onResume() {
        super.onResume()
        granted = allowed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        granted = allowed()
        setContent {
            val scope = rememberCoroutineScope()
            var pending by remember { mutableStateOf<Pair<String, (String) -> Unit>?>(null) }
            val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
                val request = pending
                pending = null
                if (request != null && uri != null) scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        runCatching { requireNotNull(contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(request.first) } }.isSuccess
                    }
                    request.second(if (ok) "Saved file" else "Could not save file")
                }
            }
            val device = remember {
                AndroidDevice(this@MainActivity) { name, text, done ->
                    pending = text to done
                    runCatching { save.launch(name) }.onFailure {
                        pending = null
                        done("No file picker on this device. Use Copy instead.")
                    }
                }
            }
            val session = remember {
                Session(device, scope, startOffline = BuildConfig.DEBUG && intent.getBooleanExtra("offlineDemo", false))
            }
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
            LaunchedEffect(session.demo) {
                if (!session.demo && !granted && !allowed()) permission.launch(LAN)
            }
            BackHandler(session.settings || session.tab != MainTab.STAT) {
                if (session.settings) session.settings = false else session.tab = MainTab.STAT
            }
            CompanionApp(session, granted) {
                if (shouldShowRequestPermissionRationale(LAN)) permission.launch(LAN)
                else startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName")))
            }
        }
    }
}

private class AndroidDevice(private val activity: ComponentActivity,
    private val save: (String, String, (String) -> Unit) -> Unit) : Device {
    override val tv = BuildConfig.IS_TV
    override val hapticSupport = !tv
    override val directory = activity.filesDir
    private val prefs = activity.getSharedPreferences("attaboy", Context.MODE_PRIVATE)
    override fun get(key: String): String? = prefs.all[key]?.toString()
    override fun put(key: String, value: String?) = prefs.edit().putString(key, value).apply()
    override fun sample(world: String) = activity.assets.open("$world.txt").bufferedReader().use { it.readText() }
    override fun map(file: String): Texture {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        activity.assets.open(file).use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply {
            inSampleSize = if (bounds.outWidth > 2048) 2 else 1
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val image = activity.assets.open(file).use { requireNotNull(BitmapFactory.decodeStream(it, null, options)) }
        return Texture(image.asImageBitmap(), bounds.outWidth, bounds.outHeight)
    }
    override fun local(map: PipboyLocalMapUpdate) = Bitmap.createBitmap(map.width, map.height, Bitmap.Config.RGB_565).also { b ->
        val row = IntArray(map.width)
        repeat(map.height) { y ->
            for (x in row.indices) row[x] = localColor(map.pixels[y * map.width + x])
            b.setPixels(row, 0, map.width, 0, y, map.width, 1)
        }
    }.asImageBitmap()

    override fun feedback(audio: Boolean, haptics: Boolean) {
        if (audio) runCatching { playPackSound(activity, "menu_navigate") }
        if (haptics && !tv) activity.window.decorView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
    override fun export(name: String, text: String, copy: Boolean, result: (String) -> Unit) {
        if (!copy) return save(name, text, result)
        val ok = runCatching {
            activity.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(name, text))
        }.isSuccess
        result(if (ok) "Copied to clipboard" else "Clipboard unavailable or data too large. Save TXT instead.")
    }
    @Composable override fun Logo(modifier: Modifier) {
        Image(painterResource(R.drawable.app_icon), null, modifier)
    }
}
