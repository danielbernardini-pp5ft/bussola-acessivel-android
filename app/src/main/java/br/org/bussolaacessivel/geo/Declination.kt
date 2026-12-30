package br.org.bussolaacessivel.geo

import br.org.bussolaacessivel.core.AngleMath

/** Referencial de norte usado para exibir azimutes. */
enum class AzimuthReference {
    MAGNETIC, TRUE
}

/** Fonte de declinação magnética (implementação real: GeomagneticField no Android). */
interface DeclinationSource {
    /**
     * Declinação magnética em graus: positiva para Leste, negativa para Oeste.
     * Retorna null se não for possível calcular.
     */
    fun declinationDegrees(
        latitude: Double,
        longitude: Double,
        altitudeM: Double,
        epochMillis: Long
    ): Double?
}

/** Resultado da resolução do referencial para uma leitura magnética. */
data class ReferenceResolution(
    val requested: AzimuthReference,
    val applied: AzimuthReference,
    val declinationEastDeg: Double?,
    val label: String,
    val note: String?
) {
    val isUsingTrueNorth: Boolean get() = applied == AzimuthReference.TRUE
}

/**
 * Conversão entre norte magnético e norte geográfico (verdadeiro).
 * Convenção: declinação positiva = Leste.
 *   azimuteVerdadeiro = azimuteMagnético + declinação
 *   azimuteMagnético = azimuteVerdadeiro - declinação
 */
object NorthReference {

    fun toTrue(magneticAzimuthDeg: Double, declinationEastDeg: Double): Double =
        AngleMath.normalize360(magneticAzimuthDeg + declinationEastDeg)

    fun toMagnetic(trueAzimuthDeg: Double, declinationEastDeg: Double): Double =
        AngleMath.normalize360(trueAzimuthDeg - declinationEastDeg)

    /**
     * Decide o referencial efetivamente usado. Se o usuário pedir norte geográfico
     * sem localização/declinação válida, mantém o norte magnético e informa claramente.
     */
    fun resolve(
        requested: AzimuthReference,
        location: GeoPoint?,
        epochMillis: Long,
        declinationSource: DeclinationSource
    ): ReferenceResolution {
        if (requested == AzimuthReference.MAGNETIC) {
            return ReferenceResolution(
                requested = requested,
                applied = AzimuthReference.MAGNETIC,
                declinationEastDeg = null,
                label = "Norte magnético",
                note = null
            )
        }
        val point = location?.takeIf { it.isValid }
        if (point == null) {
            return ReferenceResolution(
                requested = requested,
                applied = AzimuthReference.MAGNETIC,
                declinationEastDeg = null,
                label = "Norte magnético",
                note = "Localização não definida. Usando norte magnético. Defina latitude e longitude em Configurações."
            )
        }
        val declination = declinationSource
            .declinationDegrees(point.latitude, point.longitude, point.altitudeM, epochMillis)
            ?.takeIf { it.isFinite() && it in -90.0..90.0 }
        if (declination == null) {
            return ReferenceResolution(
                requested = requested,
                applied = AzimuthReference.MAGNETIC,
                declinationEastDeg = null,
                label = "Norte magnético",
                note = "Não foi possível calcular a declinação magnética. Usando norte magnético."
            )
        }
        val side = if (declination >= 0.0) "leste" else "oeste"
        val value = String.format(java.util.Locale.ROOT, "%.1f", kotlin.math.abs(declination)).replace('.', ',')
        return ReferenceResolution(
            requested = requested,
            applied = AzimuthReference.TRUE,
            declinationEastDeg = declination,
            label = "Norte geográfico",
            note = "Declinação magnética: $value° $side."
        )
    }

    /** Aplica o referencial resolvido a um azimute magnético. */
    fun apply(magneticAzimuthDeg: Double, resolution: ReferenceResolution): Double =
        if (resolution.isUsingTrueNorth) {
            toTrue(magneticAzimuthDeg, resolution.declinationEastDeg ?: 0.0)
        } else {
            AngleMath.normalize360(magneticAzimuthDeg)
        }
}
