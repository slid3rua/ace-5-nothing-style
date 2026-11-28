package com.slid3r.nothinglauncher

import android.content.*
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var controlCenterPanel: View
    private lateinit var appDrawerPanel: View
    private lateinit var tvBatteryWidget: TextView
    private lateinit var tvWeatherWidget: TextView
    private lateinit var tvDateTop: TextView

    private var allApps = listOf<PhoneApp>()
    private var torchEnabled = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            if (level >= 0) {
                tvBatteryWidget.text = "BAT $level%"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        controlCenterPanel = findViewById(R.id.controlCenterPanel)
        appDrawerPanel = findViewById(R.id.appDrawerPanel)
        tvBatteryWidget = findViewById(R.id.tvBatteryWidget)
        tvWeatherWidget = findViewById(R.id.tvWeatherWidget)
        tvDateTop = findViewById(R.id.tvDateTop)

        val dateStr = SimpleDateFormat("EEE, d MMM", Locale("uk", "UA")).format(Date()).uppercase()
        tvDateTop.text = "$dateStr // ACE 5"

        loadApps()
        setupControlCenter()
        setupGestures()
        fetchPoltavaWeather()
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onPause() {
        unregisterReceiver(batteryReceiver)
        super.onPause()
    }

    private fun loadApps() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        allApps = pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map {
                PhoneApp(
                    label = it.loadLabel(pm).toString(),
                    packageName = it.activityInfo.packageName,
                    icon = it.loadIcon(pm)
                )
            }
            .sortedBy { it.label.lowercase() }

        val rvHome: RecyclerView = findViewById(R.id.rvHomeGrid)
        rvHome.layoutManager = GridLayoutManager(this, 4)
        rvHome.adapter = AppGridAdapter(allApps.take(12), onClick = { launchApp(it) })

        val rvAll: RecyclerView = findViewById(R.id.rvAllApps)
        rvAll.layoutManager = GridLayoutManager(this, 4)
        val drawerAdapter = AppGridAdapter(allApps, onClick = {
            appDrawerPanel.visibility = View.GONE
            launchApp(it)
        })
        rvAll.adapter = drawerAdapter

        val etSearch: EditText = findViewById(R.id.etSearchApps)
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString()?.trim()?.lowercase() ?: ""
                drawerAdapter.updateList(
                    if (q.isEmpty()) allApps else allApps.filter { it.label.lowercase().contains(q) }
                )
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        findViewById<View>(R.id.btnOpenDrawer).setOnClickListener {
            appDrawerPanel.visibility = View.VISIBLE
        }
        findViewById<View>(R.id.btnCloseDrawer).setOnClickListener {
            appDrawerPanel.visibility = View.GONE
        }
    }

    private fun launchApp(app: PhoneApp) {
        packageManager.getLaunchIntentForPackage(app.packageName)?.let { startActivity(it) }
    }

    private fun setupControlCenter() {
        findViewById<View>(R.id.btnCloseControlCenter).setOnClickListener {
            controlCenterPanel.visibility = View.GONE
        }

        findViewById<View>(R.id.tileWifi).setOnClickListener {
            startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
        }
        findViewById<View>(R.id.tileMobileData).setOnClickListener {
            startActivity(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS))
        }
        findViewById<View>(R.id.tileBluetooth).setOnClickListener {
            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }
        findViewById<View>(R.id.tileSettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }

        val tileTorch: TextView = findViewById(R.id.tileTorch)
        tileTorch.setOnClickListener {
            try {
                val camManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val camId = camManager.cameraIdList.firstOrNull() ?: return@setOnClickListener
                torchEnabled = !torchEnabled
                camManager.setTorchMode(camId, torchEnabled)
                tileTorch.setBackgroundResource(if (torchEnabled) R.drawable.qs_tile_red else R.drawable.qs_tile_inactive)
            } catch (_: Exception) {
                Toast.makeText(this, "Ліхтарик недоступний", Toast.LENGTH_SHORT).show()
            }
        }

        val seekBrightness: SeekBar = findViewById(R.id.seekBrightness)
        seekBrightness.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                if (Settings.System.canWrite(this@MainActivity)) {
                    Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, progress.coerceIn(10, 255))
                } else {
                    val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))
                    startActivity(intent)
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
    }

    private fun setupGestures() {
        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (e1 == null) return false
                val diffY = e2.y - e1.y
                if (abs(diffY) > 120 && abs(vy) > 150) {
                    if (diffY > 0) {
                        controlCenterPanel.visibility = View.VISIBLE
                    } else {
                        appDrawerPanel.visibility = View.VISIBLE
                    }
                    return true
                }
                return false
            }
        })

        findViewById<View>(R.id.rootContainer).setOnTouchListener { _, event ->
            detector.onTouchEvent(event)
            false
        }
    }

    private fun fetchPoltavaWeather() {
        lifecycleScope.launch {
            val weatherText = withContext(Dispatchers.IO) {
                try {
                    val url = URL("https://api.open-meteo.com/v1/forecast?latitude=49.5883&longitude=34.5514&current_weather=true")
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 4000
                        readTimeout = 4000
                    }
                    val json = JSONObject(conn.inputStream.bufferedReader().readText())
                    val temp = Math.round(json.getJSONObject("current_weather").getDouble("temperature"))
                    "ПОЛТАВА · ${if (temp > 0) "+$temp" else "$temp"}°C"
                } catch (_: Exception) {
                    "ПОЛТАВА · OFFLINE"
                }
            }
            tvWeatherWidget.text = weatherText
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            controlCenterPanel.visibility == View.VISIBLE -> controlCenterPanel.visibility = View.GONE
            appDrawerPanel.visibility == View.VISIBLE -> appDrawerPanel.visibility = View.GONE
        }
    }
}
