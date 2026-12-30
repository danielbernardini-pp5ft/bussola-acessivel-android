package br.org.bussolaacessivel.compass

import br.org.bussolaacessivel.core.AngleMath
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Matemática de orientação em Kotlin puro (sem dependência do Android),
 * equivalente às funções SensorManager.getRotationMatrixFromVector,
 * SensorManager.getRotationMatrix e SensorManager.getOrientation.
 *
 * Referencial do mundo: X = Leste, Y = Norte, Z = Para cima.
 * A matriz R (linha por linha) converte vetores do referencial do aparelho
 * para o referencial do mundo.
 *
 * Azimute = direção da borda superior do aparelho (+Y) projetada no plano
 * horizontal: atan2(R[1], R[4]). 0° = Norte, 90° = Leste, aumentando no
 * sentido horário. Inclinação da borda superior (tilt) = asin(R[7]).
 */
object OrientationMath {

    const val MIN_ACCEL_MPS2 = 4.0
    const val MAX_ACCEL_MPS2 = 20.0
    const val MIN_MAG_UT = 5.0
    const val MAX_MAG_UT = 200.0

    private fun finite(v: FloatArray): Boolean = v.all { it.isFinite() }

    /**
     * Constrói a matriz de rotação a partir do vetor de rotação do Android
     * (3 ou 4 elementos: x, y, z, [w] = eixo * sin(theta/2), cos(theta/2)).
     * Retorna false para dados inválidos (NaN, infinito, vetor degenerado).
     */
    fun rotationMatrixFromRotationVector(values: FloatArray, out: FloatArray = FloatArray(9)): Boolean {
        if (values.size < 3 || out.size < 9) return false
        if (!values.all { it.isFinite() }) return false
        var x = values[0].toDouble()
        var y = values[1].toDouble()
        var z = values[2].toDouble()
        var w: Double
        if (values.size >= 4) {
            w = values[3].toDouble()
            if (!w.isFinite()) return false
        } else {
            val s = x * x + y * y + z * z
            if (s > 1.0005) return false
            w = sqrt((1.0 - s).coerceAtLeast(0.0))
        }
        val norm = sqrt(x * x + y * y + z * z + w * w)
        if (!norm.isFinite() || norm < 1e-6) return false
        x /= norm; y /= norm; z /= norm; w /= norm

        out[0] = (1.0 - 2.0 * (y * y + z * z)).toFloat()
        out[1] = (2.0 * (x * y - z * w)).toFloat()
        out[2] = (2.0 * (x * z + y * w)).toFloat()
        out[3] = (2.0 * (x * y + z * w)).toFloat()
        out[4] = (1.0 - 2.0 * (x * x + z * z)).toFloat()
        out[5] = (2.0 * (y * z - x * w)).toFloat()
        out[6] = (2.0 * (x * z - y * w)).toFloat()
        out[7] = (2.0 * (y * z + x * w)).toFloat()
        out[8] = (1.0 - 2.0 * (x * x + y * y)).toFloat()
        return true
    }

    /**
     * Constrói a matriz de rotação a partir do acelerômetro (gravidade) e do
     * magnetômetro, equivalente a SensorManager.getRotationMatrix.
     * Retorna false para leituras inválidas, fora de faixa ou colineares.
     */
    fun rotationMatrixFromAccelMag(
        accel: FloatArray,
        mag: FloatArray,
        out: FloatArray = FloatArray(9)
    ): Boolean {
        if (accel.size < 3 || mag.size < 3 || out.size < 9) return false
        if (!finite(accel) || !finite(mag)) return false

        val ax = accel[0].toDouble(); val ay = accel[1].toDouble(); val az = accel[2].toDouble()
        val mx = mag[0].toDouble(); val my = mag[1].toDouble(); val mz = mag[2].toDouble()

        val accelNorm = sqrt(ax * ax + ay * ay + az * az)
        val magNorm = sqrt(mx * mx + my * my + mz * mz)
        if (!accelNorm.isFinite() || accelNorm < MIN_ACCEL_MPS2 || accelNorm > MAX_ACCEL_MPS2) return false
        if (!magNorm.isFinite() || magNorm < MIN_MAG_UT || magNorm > MAX_MAG_UT) return false

        // H = M x A (Leste aproximado)
        var hx = my * az - mz * ay
        var hy = mz * ax - mx * az
        var hz = mx * ay - my * ax
        val hNorm = sqrt(hx * hx + hy * hy + hz * hz)
        // Se o campo magnético for quase paralelo à gravidade, a direção é indeterminada.
        if (!hNorm.isFinite() || hNorm < 0.05 * accelNorm * magNorm) return false
        hx /= hNorm; hy /= hNorm; hz /= hNorm

        val anx = ax / accelNorm; val any = ay / accelNorm; val anz = az / accelNorm

        // L = A x H (Norte aproximado)
        var lx = any * hz - anz * hy
        var ly = anz * hx - anx * hz
        var lz = anx * hy - any * hx
        val lNorm = sqrt(lx * lx + ly * ly + lz * lz)
        if (!lNorm.isFinite() || lNorm < 1e-6) return false
        lx /= lNorm; ly /= lNorm; lz /= lNorm

        out[0] = hx.toFloat(); out[1] = hy.toFloat(); out[2] = hz.toFloat()
        out[3] = lx.toFloat(); out[4] = ly.toFloat(); out[5] = lz.toFloat()
        out[6] = anx.toFloat(); out[7] = any.toFloat(); out[8] = anz.toFloat()
        return true
    }

    /** Azimute (graus, 0..360) da borda superior do aparelho. */
    fun azimuthDegrees(r: FloatArray): Double {
        val east = r[1].toDouble()
        val north = r[4].toDouble()
        if (!east.isFinite() || !north.isFinite() || (east == 0.0 && north == 0.0)) return 0.0
        return AngleMath.normalize360(Math.toDegrees(atan2(east, north)))
    }

    /** Inclinação da borda superior acima do horizonte (graus, -90..90). */
    fun tiltDegrees(r: FloatArray): Double {
        val up = r[7].toDouble().coerceIn(-1.0, 1.0)
        if (!up.isFinite()) return 0.0
        return Math.toDegrees(asin(up))
    }
}
