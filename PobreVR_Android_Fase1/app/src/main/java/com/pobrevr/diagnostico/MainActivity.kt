package com.pobrevr.diagnostico

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.*
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.*
import android.graphics.Typeface
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.text.method.ScrollingMovementMethod

class MainActivity : Activity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private lateinit var reportView: TextView
    private lateinit var sensorView: TextView
    private lateinit var gamepadView: TextView
    private lateinit var cameraView: TextView
    private val sensorResults = linkedMapOf<String, String>()
    private var gyro: Sensor? = null
    private var accel: Sensor? = null
    private var magnet: Sensor? = null
    private var lastGyro = "Aguardando leitura"
    private var lastAccel = "Aguardando leitura"
    private var lastMagnet = "Aguardando leitura"
    private var lastGamepad = "Ainda não detectado"
    private var lastCamera = "Ainda não testada"
    private var cameraPermissionGranted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        magnet = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        buildUi()
        refreshSensorInventory()
        refreshGamepads()
    }

    private fun buildUi() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 34, 36, 40)
            setBackgroundColor(Color.rgb(9, 13, 24))
        }
        scroll.addView(root)
        setContentView(scroll)

        fun text(value: String, size: Float = 15f, bold: Boolean = false): TextView =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(Color.rgb(235, 241, 255))
                if (bold) setTypeface(null, Typeface.BOLD)
                setPadding(0, 8, 0, 8)
            }
        fun section(title: String) {
            root.addView(text(title, 19f, true))
        }
        fun button(label: String, action: () -> Unit) {
            root.addView(Button(this).apply {
                text = label
                setOnClickListener { action() }
            })
        }
        root.addView(text("POBREVR", 30f, true))
        root.addView(text("DIAGNÓSTICO NATIVO · FASE 1", 13f, true).apply {
            setTextColor(Color.rgb(142, 163, 200))
        })
        root.addView(text("Teste os sensores reais do Galaxy A15, a câmera traseira e o controle Bluetooth. Os dados ficam no aparelho."))
        section("1. Sensores físicos")
        sensorView = text("Verificando sensores…")
        root.addView(sensorView)
        button("Iniciar leitura dos sensores") {
            sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(this, magnet, SensorManager.SENSOR_DELAY_UI)
            gyro?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
            sensorView.text = sensorSummary() + "\n\nMova o celular devagar para observar os valores."
        }
        button("Parar leitura") { sensorManager.unregisterListener(this); sensorView.text = sensorSummary() }
        section("2. Câmeras disponíveis")
        cameraView = text("Ainda não testada")
        root.addView(cameraView)
        button("Verificar câmera traseira e pedir permissão") { checkCamera() }
        section("3. Controle Bluetooth / gamepad")
        gamepadView = text("Ainda não detectado")
        root.addView(gamepadView)
        button("Atualizar lista de controles") { refreshGamepads() }
        section("4. Relatório")
        button("Gerar relatório") { reportView.text = makeReport() }
        button("Selecionar texto do relatório") {
            reportView.requestFocus()
            Toast.makeText(this, "Pressione e segure o texto para selecionar e copiar.", Toast.LENGTH_LONG).show()
        }
        reportView = text("Relatório ainda não gerado").apply {
            setTextColor(Color.rgb(190, 207, 235))
            movementMethod = ScrollingMovementMethod()
            textIsSelectable = true
            setPadding(14, 14, 14, 14)
            setBackgroundColor(Color.rgb(18, 26, 43))
        }
        root.addView(reportView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(text("Nota: orientação do Android pode ser calculada pela fusão de sensores. A presença de eventos de orientação não prova que existe giroscópio físico."))
    }

    private fun refreshSensorInventory() {
        sensorResults["Giroscópio"] = if (gyro != null) "PRESENTE" else "NÃO ENCONTRADO"
        sensorResults["Acelerômetro"] = if (accel != null) "PRESENTE" else "NÃO ENCONTRADO"
        sensorResults["Magnetômetro"] = if (magnet != null) "PRESENTE" else "NÃO ENCONTRADO"
        sensorView.text = sensorSummary()
    }

    private fun sensorSummary(): String =
        sensorResults.entries.joinToString("\n") { "${it.key}: ${it.value}" } +
        "\n\nGiroscópio: $lastGyro\nAcelerômetro: $lastAccel\nMagnetômetro: $lastMagnet"

    override fun onSensorChanged(event: SensorEvent) {
        val v = event.values.joinToString(", ") { "%.3f".format(it) }
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> lastGyro = v
            Sensor.TYPE_ACCELEROMETER -> lastAccel = v
            Sensor.TYPE_MAGNETIC_FIELD -> lastMagnet = v
        }
        sensorView.text = sensorSummary()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun checkCamera() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 100)
            return
        }
        inspectCameras()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) {
            cameraPermissionGranted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            if (cameraPermissionGranted) inspectCameras()
            else {
                lastCamera = "Permissão negada"
                cameraView.text = lastCamera
            }
        }
    }

    private fun inspectCameras() {
        try {
            val manager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val lines = manager.cameraIdList.map { id ->
                val c = manager.getCameraCharacteristics(id)
                val facing = when (c.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_BACK -> "TRASEIRA"
                    CameraCharacteristics.LENS_FACING_FRONT -> "FRONTAL"
                    CameraCharacteristics.LENS_FACING_EXTERNAL -> "EXTERNA"
                    else -> "DESCONHECIDA"
                }
                "Câmera $id: $facing"
            }
            lastCamera = if (lines.isEmpty()) "Nenhuma câmera listada" else lines.joinToString("\n")
            cameraView.text = lastCamera
        } catch (e: Exception) {
            lastCamera = "Erro ao consultar câmera: ${e.message}"
            cameraView.text = lastCamera
        }
    }

    private fun refreshGamepads() {
        val ids = InputDevice.getDeviceIds()
        val found = ids.mapNotNull { id ->
            val d = InputDevice.getDevice(id) ?: return@mapNotNull null
            val sources = d.sources
            val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (isGamepad) "${d.name} (ID $id)" else null
        }
        lastGamepad = if (found.isEmpty()) "Nenhum gamepad reconhecido pelo Android.\nConfirme o pareamento e pressione um botão." else found.joinToString("\n")
        gamepadView.text = lastGamepad
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.deviceId != KeyEvent.DEVICE_ID_UNKNOWN) {
            val device = InputDevice.getDevice(event.deviceId)
            if (device != null && ((device.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                        (device.sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK)) {
                lastGamepad = "Entrada recebida: ${device.name}\nTecla: ${event.keyCode}\nAção: ${event.action}"
                gamepadView.text = lastGamepad
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val device = InputDevice.getDevice(event.deviceId)
        if (device != null && ((device.sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
                    (device.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD)) {
            lastGamepad = "Controle ativo: ${device.name}\nEixos X/Y: ${event.getAxisValue(MotionEvent.AXIS_X)}, ${event.getAxisValue(MotionEvent.AXIS_Y)}"
            gamepadView.text = lastGamepad
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    private fun makeReport(): String = """
POBREVR — RELATÓRIO FASE 1
Modelo informado: Samsung Galaxy A15
Android: ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})
Fabricante/modelo: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}

SENSORES
${sensorResults.entries.joinToString("\n") { "${it.key}: ${it.value}" }}
Último giroscópio: $lastGyro
Último acelerômetro: $lastAccel
Último magnetômetro: $lastMagnet

CÂMERAS
$lastCamera

CONTROLE
$lastGamepad

Observação: este app consulta sensores físicos via Android SensorManager. Isso é mais confiável para identificar a presença do giroscópio do que inferir pela orientação do navegador.
""".trimIndent()

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }
}
