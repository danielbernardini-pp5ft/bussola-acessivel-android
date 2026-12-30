package br.org.bussolaacessivel.compass

import br.org.bussolaacessivel.core.AngleMath
import kotlin.math.floor

/** Sistemas de classificação de direções suportados. */
enum class DirectionSystem(val count: Int) {
    EIGHT(8), SIXTEEN(16), THIRTY_TWO(32)
}

/** Direção classificada para um azimute. */
data class DirectionInfo(
    val index: Int,
    val name: String,
    val shortName: String,
    val centerDegrees: Double,
    val system: DirectionSystem
)

/**
 * Classificação de azimutes em 8, 16 ou 32 direções (rosa dos ventos em português).
 * O setor de cada direção é centrado no seu azimute nominal.
 */
object DirectionClassifier {

    // 16 direções: índice 0 = Norte, avançando 22,5° no sentido horário.
    private val names16 = arrayOf(
        "Norte", "Norte-nordeste", "Nordeste", "Lés-nordeste",
        "Leste", "Lés-sudeste", "Sudeste", "Sul-sudeste",
        "Sul", "Sul-sudoeste", "Sudoeste", "Oés-sudoeste",
        "Oeste", "Oés-noroeste", "Noroeste", "Norte-noroeste"
    )
    private val shorts16 = arrayOf(
        "N", "NNE", "NE", "ENE", "L", "ESE", "SE", "SSE",
        "S", "SSO", "SO", "OSO", "O", "ONO", "NO", "NNO"
    )

    // Direções de quarto da rosa dos 32 pontos (índices ímpares).
    // Cada uma fica entre duas direções principais de 8 pontos.
    private val quarterNames = arrayOf(
        "Norte quarto nordeste", "Nordeste quarto norte",
        "Nordeste quarto leste", "Leste quarto nordeste",
        "Leste quarto sudeste", "Sudeste quarto leste",
        "Sudeste quarto sul", "Sul quarto sudeste",
        "Sul quarto sudoeste", "Sudoeste quarto sul",
        "Sudoeste quarto oeste", "Oeste quarto sudoeste",
        "Oeste quarto noroeste", "Noroeste quarto oeste",
        "Noroeste quarto norte", "Norte quarto noroeste"
    )
    private val quarterShorts = arrayOf(
        "N q NE", "NE q N", "NE q L", "L q NE",
        "L q SE", "SE q L", "SE q S", "S q SE",
        "S q SO", "SO q S", "SO q O", "O q SO",
        "O q NO", "NO q O", "NO q N", "N q NO"
    )

    /** Classifica um azimute no sistema escolhido. */
    fun classify(azimuthDeg: Double, system: DirectionSystem): DirectionInfo {
        val az = AngleMath.normalize360(azimuthDeg)
        val count = system.count
        val sector = 360.0 / count
        val index = (floor(((az + sector / 2.0) % 360.0) / sector).toInt()).coerceIn(0, count - 1)
        val center = index * sector

        return when (system) {
            DirectionSystem.EIGHT -> {
                val i16 = index * 2
                DirectionInfo(index, names16[i16], shorts16[i16], center, system)
            }
            DirectionSystem.SIXTEEN -> {
                DirectionInfo(index, names16[index], shorts16[index], center, system)
            }
            DirectionSystem.THIRTY_TWO -> {
                if (index % 2 == 0) {
                    val i16 = index / 2
                    DirectionInfo(index, names16[i16], shorts16[i16], center, system)
                } else {
                    val q = index / 2
                    DirectionInfo(index, quarterNames[q], quarterShorts[q], center, system)
                }
            }
        }
    }

    /** Direção cardinal de 8 pontos (usada, por exemplo, no feedback tátil). */
    fun cardinal8(azimuthDeg: Double): DirectionInfo =
        classify(azimuthDeg, DirectionSystem.EIGHT)

    /**
     * Verifica se o azimute está fora do intervalo esperado de um campo magnético terrestre.
     * Usado como heurística de interferência; não substitui a precisão informada pelo Android.
     */
    fun describeNearestCardinal(azimuthDeg: Double): String = cardinal8(azimuthDeg).name
}
