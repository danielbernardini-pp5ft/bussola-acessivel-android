package br.org.bussolaacessivel.compass

import br.org.bussolaacessivel.core.PortugueseNumbers

/**
 * Monta os textos falados/descritivos da bússola.
 * O aplicativo NÃO usa TextToSpeech: estes textos são apenas rótulos
 * semânticos lidos pelo leitor de tela ativo (TalkBack ou outro).
 */
object AzimuthSpeech {

    /** Ex.: "Nordeste, quarenta e cinco graus." */
    fun spokenAzimuth(azimuthDeg: Double, system: DirectionSystem, decimals: Int): String {
        val direction = DirectionClassifier.classify(azimuthDeg, system)
        val degrees = PortugueseNumbers.degreeWords(
            br.org.bussolaacessivel.core.AngleMath.normalize360(azimuthDeg),
            decimals.coerceIn(0, 1)
        )
        return "${direction.name}, $degrees."
    }

    /** Ex.: "Direção atual: Nordeste, quarenta e cinco graus." */
    fun spokenCurrentDirection(azimuthDeg: Double, system: DirectionSystem, decimals: Int): String =
        "Direção atual: ${spokenAzimuth(azimuthDeg, system, decimals)}"

    /** Instrução de giro escrita com algarismos (para exibição): "Faltam 20 graus no sentido horário." */
    fun turnInstructionText(signedDifferenceDeg: Double, decimals: Int): String {
        val absValue = kotlin.math.abs(signedDifferenceDeg)
        val number = PortugueseNumbers.formatNumber(absValue, decimals.coerceIn(0, 1))
        val singular = number == "1" || number == "1,0"
        val phrase = if (singular) "Falta 1 grau" else "Faltam $number graus"
        return if (signedDifferenceDeg >= 0) {
            "$phrase no sentido horário."
        } else {
            "$phrase no sentido anti-horário."
        }
    }

    /** Instrução de giro com os graus escritos por extenso (para leitores de tela). */
    fun spokenTurnInstruction(signedDifferenceDeg: Double, decimals: Int): String {
        val places = decimals.coerceIn(0, 1)
        val absText = PortugueseNumbers.degreeWords(kotlin.math.abs(signedDifferenceDeg), places)
        val singular = br.org.bussolaacessivel.core.AngleMath.roundTo(kotlin.math.abs(signedDifferenceDeg), places) == 1.0
        return if (signedDifferenceDeg >= 0) {
            "${if (singular) "Falta" else "Faltam"} $absText no sentido horário."
        } else {
            "${if (singular) "Falta" else "Faltam"} $absText no sentido anti-horário."
        }
    }
}
