package br.org.bussolaacessivel.compass

/** Textos acessíveis de estado da bússola (calibração, estabilidade, sensores). */
object CompassTexts {

    fun calibrationText(accuracy: AccuracyLevel): String = when (accuracy) {
        AccuracyLevel.HIGH -> "Calibração alta. Precisão boa."
        AccuracyLevel.MEDIUM -> "Calibração média. Precisão razoável."
        AccuracyLevel.LOW -> "Calibração baixa. Calibre a bússola para melhorar a precisão."
        AccuracyLevel.UNRELIABLE -> "Calibração necessária. O sensor está com precisão não confiável."
        AccuracyLevel.UNKNOWN -> "Precisão de calibração ainda não informada pelo sistema."
    }

    fun stabilityText(stability: SensorStability): String = when (stability) {
        SensorStability.STABLE -> "Leitura estável."
        SensorStability.MODERATE -> "Leitura moderada. Mantenha o aparelho firme."
        SensorStability.UNSTABLE -> "Leitura instável. Mantenha o aparelho firme e afaste-o de objetos metálicos."
        SensorStability.UNKNOWN -> "Verificando estabilidade…"
    }

    fun interferenceText(interference: Boolean): String =
        if (interference) {
            "Possível interferência magnética detectada. Afaste o aparelho de ímãs, metais, alto-falantes, cabos de energia e estruturas metálicas."
        } else {
            "Nenhuma interferência magnética detectada."
        }

    fun fieldStrengthText(ut: Double?): String =
        if (ut == null || !ut.isFinite()) {
            "Não medido"
        } else {
            val value = String.format(java.util.Locale.ROOT, "%.0f", ut).replace('.', ',')
            "$value µT (esperado na superfície da Terra: aproximadamente 25 a 65 µT)"
        }

    fun sourceText(source: SensorSource): String = when (source) {
        SensorSource.ROTATION_VECTOR -> "Vetor de rotação (fusão do Android), conferido com o magnetômetro"
        SensorSource.ACCEL_MAG -> "Acelerômetro e magnetômetro"
        SensorSource.NONE -> "Nenhuma fonte disponível"
    }

    fun sensorsSummary(availability: SensorAvailability, source: SensorSource): String = buildString {
        appendLine("Sensores encontrados neste aparelho:")
        appendLine("• Vetor de rotação: ${present(availability.rotationVector)}")
        appendLine("• Magnetômetro: ${present(availability.magnetometer)}")
        appendLine("• Acelerômetro: ${present(availability.accelerometer)}")
        appendLine("• Giroscópio: ${present(availability.gyroscope)}")
        appendLine("• Sensor de orientação (antigo): ${present(availability.orientation)}")
        appendLine("• Vetor de rotação do jogo (sem magnetômetro): ${present(availability.gameRotationVector)}")
        append("Fonte usada para a bússola: ${sourceText(source)}.")
    }

    private fun present(value: Boolean): String = if (value) "disponível" else "indisponível"

    fun referenceSummary(label: String, note: String?): String =
        if (note.isNullOrBlank()) "Referencial: $label." else "Referencial: $label. $note"

    const val CALIBRATION_HELP_TEXT: String =
        "A calibração da bússola é feita pelo próprio Android e não pode ser iniciada por comando do aplicativo.\n\n" +
            "Para melhorar a precisão:\n" +
            "1. Afaste o telefone de ímãs, alto-falantes, cabos de energia, objetos metálicos e estruturas de metal.\n" +
            "2. Segure o telefone na horizontal, com a tela para cima e a borda superior apontando para frente.\n" +
            "3. Faça movimentos suaves em forma de oito no ar, girando o telefone para todos os lados, por alguns segundos.\n" +
            "4. Volte a esta tela e consulte o estado da calibração e a precisão informada pelo sistema.\n" +
            "5. Se a calibração continuar baixa, repita o movimento longe de interferências e reinicie o telefone se necessário.\n\n" +
            "O aplicativo mostra o estado informado pelo Android. Ele nunca afirma que o sensor está calibrado sem essa indicação do sistema."
}
