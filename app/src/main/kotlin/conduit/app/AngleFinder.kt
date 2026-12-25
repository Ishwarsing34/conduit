package conduit.app

import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Which way the phone is held, worked out from gravity. All in degrees. */
data class Pose(
    /** How far the phone has turned within the plane of its own screen, -180 to 180. */
    val turn: Double,
    /** How far the screen leans back or forward from upright. */
    val facing: Double,
    /** How far the long edge leans from level. */
    val lean: Double,
)

/** Smooths tilt sensor readings. Holds no Android types, so it can be tested. */
class TiltMeter {
    private var smooth: FloatArray? = null
    private var calm = 0

    /** Null until the first reading. */
    var pose: Pose? = null; private set
    val steady: Boolean get() = calm >= CALM_READINGS

    fun add(x: Float, y: Float, z: Float) {
        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return
        val now = floatArrayOf(x, y, z)
        val s = smooth ?: now.copyOf().also { smooth = it }
        var moved = 0f
        for (i in 0..2) { moved += abs(now[i] - s[i]); s[i] += SMOOTHING * (now[i] - s[i]) }
        val (sx, sy, sz) = s.map { it.toDouble() }
        // While the phone moves, the sensor feels more than gravity and the angle is wrong.
        calm = if (moved < 0.3f && sqrt(sx * sx + sy * sy + sz * sz) in 9.0..10.6) calm + 1 else 0
        pose = Pose(
            Math.toDegrees(atan2(sy, sx)), Math.toDegrees(atan2(sz, hypot(sx, sy))), Math.toDegrees(atan2(sy, hypot(sx, sz))),
        )
    }

    private companion object { const val SMOOTHING = 0.15f; const val CALM_READINGS = 10 }
}

/** The result of comparing the straight part with the bent part. */
sealed interface Measured {
    data class Angle(val degrees: Double) : Measured
    data class Unsure(val why: String) : Measured
}

/**
 * The bend is how far the phone turned in the plane of its screen. That stays right past 90 degrees, and when the
 * bend leans to one side, as long as the screen faces the same way both times.
 */
fun measureBend(straight: Pose, bent: Pose): Measured {
    if (maxOf(abs(straight.facing), abs(bent.facing)) > 45) return Measured.Unsure("The bend is lying too flat. Turn the pipe so the bend points up or down.")
    if (abs(straight.facing - bent.facing) > 10) return Measured.Unsure("Keep the screen facing the same way as in step 1.")
    val turned = abs(bent.turn - straight.turn).let { if (it > 180) 360 - it else it }
    // Hand bends stop near 90 degrees, so a bigger number means the phone was turned end for end.
    if (turned > 120) return Measured.Unsure("The phone looks turned around. Keep its top pointing the same way along the pipe.")
    return Measured.Angle(turned)
}

/** Nearest half degree. The sensor is not good enough to show more. */
fun halfDegrees(angle: Double): String = degrees((angle * 2).roundToInt() * 5)

@Composable
fun AngleFinderScreen() = Page {
    val context = LocalContext.current
    val sensors = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensor = remember { sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    if (sensor == null) { Alert("This phone has no tilt sensor, so it cannot measure angles."); return@Page }

    val meter = remember { TiltMeter() }
    var pose by remember { mutableStateOf<Pose?>(null) }
    var steady by remember { mutableStateOf(false) }
    // Not saved: if the user leaves, the pipe may have moved, so they must start again.
    var start by remember { mutableStateOf<Pose?>(null) }
    KeepScreenOn()
    // Turning the phone is the whole point here, so the screen must not rotate and lose the first reading.
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    // Only reads the sensor while this screen is in front.
    LifecycleResumeEffect(sensor) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                meter.add(event.values[0], event.values[1], event.values[2])
                pose = meter.pose; steady = meter.steady
            }
            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onPauseOrDispose { sensors.unregisterListener(listener); start = null }
    }

    val from = start
    val now = pose
    val measured = if (from != null && now != null) measureBend(from, now) else null
    Text("Hold the pipe so the bend points up or down, not flat like on a table.", style = MaterialTheme.typography.bodyLarge)
    Heading(if (from == null) "Step 1: the straight part" else "Step 2: the bent part")
    Text(
        if (from == null) "Stand the phone's long edge on the straight part of the pipe, with the screen facing you, then tap the button. Use the edge without buttons."
        else "Without moving the pipe, stand the same edge on the bent part. Keep the screen facing you and the top of the phone pointing the same way along the pipe.",
        style = MaterialTheme.typography.bodyLarge,
    )
    Panel {
        Quiet(if (from == null) "Lean from level" else "Bend angle")
        val angle = if (from == null) now?.lean?.let(::abs) else (measured as? Measured.Angle)?.degrees
        Text(if (angle == null) "–" else halfDegrees(angle), style = MaterialTheme.typography.displayLarge)
        Quiet(if (now == null) "Waiting for the sensor" else if (steady) "Steady" else "Hold the phone still")
    }
    if (measured is Measured.Unsure) Alert(measured.why)
    if (from == null) Button({ start = now }, enabled = now != null && steady) { Text("Set the straight part", Modifier.padding(vertical = 8.dp)) }
    else Button({ start = null }) { Text("Measure again", Modifier.padding(vertical = 8.dp)) }
    Quiet("Use this as a quick check. Expect it to be out by a degree or two, and more if a phone case or camera bump lifts the edge. Use a proper level or angle gauge when it matters.")
}
