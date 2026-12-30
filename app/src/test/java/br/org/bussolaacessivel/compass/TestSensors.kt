package br.org.bussolaacessivel.compass

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Geradores de dados simulados dos sensores (sem hardware) para testes. */
object TestSensors {

    /**
     * Matriz de rotação aparelho -> mundo (Leste, Norte, Para cima) para um
     * aparelho com a borda superior no azimute indicado e inclinada [tiltDeg]
     * acima do horizonte: R = Rz(azimute) * Rx(tilt).
     */
    fun rotationMatrix(azimuthDeg: Double, tiltDeg: Double = 0.0): FloatArray {
        val a = Math.toRadians(azimuthDeg)
        val t = Math.toRadians(tiltDeg)
        val ca = cos(a).toFloat()
        val sa = sin(a).toFloat()
        val ct = cos(t).toFloat()
        val st = sin(t).toFloat()
        return floatArrayOf(
            ca, sa * ct, -sa * st,
            -sa, ca * ct, -ca * st,
            0f, st, ct
        )
    }

    /** Vetor de rotação (3 ou 4 elementos) correspondente à atitude indicada. */
    fun rotationVector(azimuthDeg: Double, tiltDeg: Double = 0.0, fourComponents: Boolean = false): FloatArray {
        val r = rotationMatrix(azimuthDeg, tiltDeg)
        val trace = (r[0] + r[4] + r[8]).toDouble()
        val w: Double
        val x: Double
        val y: Double
        val z: Double
        if (trace > 0.0) {
            val s = sqrt(trace + 1.0) * 2.0
            w = 0.25 * s
            x = (r[7] - r[5]) / s
            y = (r[2] - r[6]) / s
            z = (r[3] - r[1]) / s
        } else if (r[0] > r[4] && r[0] > r[8]) {
            val s = sqrt(1.0 + r[0] - r[4] - r[8]) * 2.0
            w = (r[7] - r[5]) / s
            x = 0.25 * s
            y = (r[1] + r[3]) / s
            z = (r[2] + r[6]) / s
        } else if (r[4] > r[8]) {
            val s = sqrt(1.0 + r[4] - r[0] - r[8]) * 2.0
            w = (r[2] - r[6]) / s
            x = (r[1] + r[3]) / s
            y = 0.25 * s
            z = (r[5] + r[7]) / s
        } else {
            val s = sqrt(1.0 + r[8] - r[0] - r[4]) * 2.0
            w = (r[3] - r[1]) / s
            x = (r[2] + r[6]) / s
            y = (r[5] + r[7]) / s
            z = 0.25 * s
        }
        // Forma canônica do vetor de rotação do Android: w >= 0 (ângulo em [0, pi]).
        val sign = if (w < 0.0) -1.0 else 1.0
        val cw = w * sign
        val cx = x * sign
        val cy = y * sign
        val cz = z * sign
        return if (fourComponents) {
            floatArrayOf(cx.toFloat(), cy.toFloat(), cz.toFloat(), cw.toFloat())
        } else {
            floatArrayOf(cx.toFloat(), cy.toFloat(), cz.toFloat())
        }
    }

    /** Leitura do acelerômetro (reação ao peso, para cima) para a atitude indicada. */
    fun accelerometer(azimuthDeg: Double = 0.0, tiltDeg: Double = 0.0, gravity: Double = 9.80665): FloatArray {
        val r = rotationMatrix(azimuthDeg, tiltDeg)
        // vetor do mundo (0, 0, +g) expresso no referencial do aparelho: R^T * w
        return floatArrayOf(
            (r[6] * gravity).toFloat(),
            (r[7] * gravity).toFloat(),
            (r[8] * gravity).toFloat()
        )
    }

    /** Leitura do magnetômetro para a atitude indicada. */
    fun magnetometer(
        azimuthDeg: Double,
        tiltDeg: Double = 0.0,
        strengthUt: Double = 25.0,
        inclinationDeg: Double = -35.0
    ): FloatArray {
        val r = rotationMatrix(azimuthDeg, tiltDeg)
        val inc = Math.toRadians(inclinationDeg)
        // Mundo (Leste, Norte, Para cima): campo aponta para o norte e para baixo (inclinação negativa)
        val wx = 0.0
        val wy = strengthUt * cos(inc)
        val wz = strengthUt * sin(inc)
        return floatArrayOf(
            (r[0] * wx + r[3] * wy + r[6] * wz).toFloat(),
            (r[1] * wx + r[4] * wy + r[7] * wz).toFloat(),
            (r[2] * wx + r[5] * wy + r[8] * wz).toFloat()
        )
    }
}
