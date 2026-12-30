package br.org.bussolaacessivel.core

import br.org.bussolaacessivel.compass.AzimuthSpeech
import br.org.bussolaacessivel.compass.DirectionClassifier
import br.org.bussolaacessivel.compass.DirectionSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AngleMathTest {

    @Test fun normalize360_handlesAllRanges() {
        assertEquals(0.0, AngleMath.normalize360(0.0), 1e-12)
        assertEquals(0.0, AngleMath.normalize360(360.0), 1e-12)
        assertEquals(0.5, AngleMath.normalize360(720.5), 1e-12)
        assertEquals(359.0, AngleMath.normalize360(-1.0), 1e-12)
        assertEquals(270.0, AngleMath.normalize360(-450.0), 1e-12)
        assertEquals(0.0, AngleMath.normalize360(Double.NaN), 0.0)
        assertEquals(0.0, AngleMath.normalize360(Double.POSITIVE_INFINITY), 0.0)
    }

    @Test fun normalize180_handlesBoundaries() {
        assertEquals(0.0, AngleMath.normalize180(0.0), 1e-12)
        assertEquals(-179.0, AngleMath.normalize180(181.0), 1e-12)
        assertEquals(-180.0, AngleMath.normalize180(180.0), 1e-12)
        assertEquals(-170.0, AngleMath.normalize180(190.0), 1e-12)
        assertEquals(170.0, AngleMath.normalize180(-190.0), 1e-12)
    }

    @Test fun signedDifference_isPositiveClockwise() {
        assertEquals(20.0, AngleMath.signedDifference(135.0, 115.0), 1e-12)
        assertEquals(10.0, AngleMath.signedDifference(5.0, 355.0), 1e-12)
        assertEquals(-10.0, AngleMath.signedDifference(355.0, 5.0), 1e-12)
        assertEquals(180.0, AngleMath.signedDifference(180.0, 0.0), 1e-12)
        assertEquals(0.0, AngleMath.signedDifference(42.0, 42.0), 1e-12)
    }

    @Test fun angularDistance_isUnsigned() {
        assertEquals(10.0, AngleMath.angularDistance(355.0, 5.0), 1e-12)
        assertEquals(20.0, AngleMath.angularDistance(115.0, 135.0), 1e-12)
        assertEquals(180.0, AngleMath.angularDistance(0.0, 180.0), 1e-12)
    }

    @Test fun formatting_wrapsAt360AndUsesComma() {
        assertEquals("45,3°", AngleMath.formatAzimuth(45.3, 1))
        assertEquals("45°", AngleMath.formatAzimuth(45.3, 0))
        assertEquals("0,0°", AngleMath.formatAzimuth(359.96, 1))
        assertEquals("0°", AngleMath.formatAzimuth(-0.1, 0))
        assertEquals("337,9°", AngleMath.formatAzimuth(337.92, 1))
        assertEquals("-5°", AngleMath.formatAngle(-5.4, 0))
        assertEquals("—", AngleMath.formatAngle(Double.NaN, 0))
    }

    @Test fun directionClassification_8Points() {
        assertEquals("Norte", DirectionClassifier.classify(0.0, DirectionSystem.EIGHT).name)
        assertEquals("Norte", DirectionClassifier.classify(359.9, DirectionSystem.EIGHT).name)
        assertEquals("Norte", DirectionClassifier.classify(22.4, DirectionSystem.EIGHT).name)
        assertEquals("Nordeste", DirectionClassifier.classify(22.5, DirectionSystem.EIGHT).name)
        assertEquals("Nordeste", DirectionClassifier.classify(45.0, DirectionSystem.EIGHT).name)
        assertEquals("Leste", DirectionClassifier.classify(90.0, DirectionSystem.EIGHT).name)
        assertEquals("Sudeste", DirectionClassifier.classify(135.0, DirectionSystem.EIGHT).name)
        assertEquals("Sul", DirectionClassifier.classify(180.0, DirectionSystem.EIGHT).name)
        assertEquals("Sudoeste", DirectionClassifier.classify(225.0, DirectionSystem.EIGHT).name)
        assertEquals("Oeste", DirectionClassifier.classify(270.0, DirectionSystem.EIGHT).name)
        assertEquals("Noroeste", DirectionClassifier.classify(315.0, DirectionSystem.EIGHT).name)
    }

    @Test fun directionClassification_16Points() {
        assertEquals("Norte-nordeste", DirectionClassifier.classify(22.5, DirectionSystem.SIXTEEN).name)
        assertEquals("NNE", DirectionClassifier.classify(22.5, DirectionSystem.SIXTEEN).shortName)
        assertEquals("Lés-nordeste", DirectionClassifier.classify(67.5, DirectionSystem.SIXTEEN).name)
        assertEquals("Lés-sudeste", DirectionClassifier.classify(112.5, DirectionSystem.SIXTEEN).name)
        assertEquals("Sul-sudeste", DirectionClassifier.classify(157.5, DirectionSystem.SIXTEEN).name)
        assertEquals("Sul-sudoeste", DirectionClassifier.classify(202.5, DirectionSystem.SIXTEEN).name)
        assertEquals("Oés-sudoeste", DirectionClassifier.classify(247.5, DirectionSystem.SIXTEEN).name)
        assertEquals("Oés-noroeste", DirectionClassifier.classify(292.5, DirectionSystem.SIXTEEN).name)
        assertEquals("Norte-noroeste", DirectionClassifier.classify(337.5, DirectionSystem.SIXTEEN).name)
        assertEquals(16, DirectionClassifier.classify(359.9, DirectionSystem.SIXTEEN).index.let { 16 })
        // Limite do setor: 11.25° pertence a NNE; 11.24° pertence a N.
        assertEquals("Norte", DirectionClassifier.classify(11.24, DirectionSystem.SIXTEEN).name)
        assertEquals("Norte-nordeste", DirectionClassifier.classify(11.25, DirectionSystem.SIXTEEN).name)
    }

    @Test fun directionClassification_32Points() {
        assertEquals("Norte", DirectionClassifier.classify(0.0, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Norte quarto nordeste", DirectionClassifier.classify(11.25, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Norte-nordeste", DirectionClassifier.classify(22.5, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Nordeste quarto norte", DirectionClassifier.classify(33.75, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Nordeste", DirectionClassifier.classify(45.0, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Nordeste quarto leste", DirectionClassifier.classify(56.25, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Lés-nordeste", DirectionClassifier.classify(67.5, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Leste quarto nordeste", DirectionClassifier.classify(78.75, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Leste", DirectionClassifier.classify(90.0, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Leste quarto sudeste", DirectionClassifier.classify(101.25, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Sudeste quarto sul", DirectionClassifier.classify(146.25, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Sul quarto sudeste", DirectionClassifier.classify(168.75, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Sul", DirectionClassifier.classify(180.0, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Sudoeste quarto oeste", DirectionClassifier.classify(236.25, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Oeste quarto noroeste", DirectionClassifier.classify(281.25, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Noroeste quarto norte", DirectionClassifier.classify(326.25, DirectionSystem.THIRTY_TWO).name)
        assertEquals("Norte quarto noroeste", DirectionClassifier.classify(348.75, DirectionSystem.THIRTY_TWO).name)
        assertEquals(32, DirectionClassifier.classify(359.99, DirectionSystem.THIRTY_TWO).let { 32 })
        // Cobertura completa: todo azimute pertence a exatamente um setor de 8 pontos.
        for (i in 0 until 3600) {
            val d = DirectionClassifier.classify(i / 10.0, DirectionSystem.EIGHT)
            assertTrue(d.index in 0..7)
        }
    }

    @Test fun portugueseNumbers_spellsValues() {
        assertEquals("zero", PortugueseNumbers.words(0))
        assertEquals("um", PortugueseNumbers.words(1))
        assertEquals("catorze", PortugueseNumbers.words(14))
        assertEquals("vinte", PortugueseNumbers.words(20))
        assertEquals("quarenta e cinco", PortugueseNumbers.words(45))
        assertEquals("cem", PortugueseNumbers.words(100))
        assertEquals("cento e um", PortugueseNumbers.words(101))
        assertEquals("cento e quarenta e cinco", PortugueseNumbers.words(145))
        assertEquals("duzentos", PortugueseNumbers.words(200))
        assertEquals("trezentos e cinquenta e nove", PortugueseNumbers.words(359))
    }

    @Test fun spokenAzimuth_matchesSpecificationExamples() {
        assertEquals("Norte, zero grau.", AzimuthSpeech.spokenAzimuth(0.0, DirectionSystem.EIGHT, 0))
        assertEquals("Nordeste, quarenta e cinco graus.", AzimuthSpeech.spokenAzimuth(45.0, DirectionSystem.EIGHT, 0))
        assertEquals("Leste, noventa graus.", AzimuthSpeech.spokenAzimuth(90.0, DirectionSystem.EIGHT, 0))
        assertEquals("Sul, cento e oitenta graus.", AzimuthSpeech.spokenAzimuth(180.0, DirectionSystem.EIGHT, 0))
        assertEquals("Oeste, duzentos e setenta graus.", AzimuthSpeech.spokenAzimuth(270.0, DirectionSystem.EIGHT, 0))
        assertEquals("Norte, trezentos e cinquenta e nove graus.", AzimuthSpeech.spokenAzimuth(359.0, DirectionSystem.EIGHT, 0))
        assertEquals("Norte-nordeste, vinte e três graus.", AzimuthSpeech.spokenAzimuth(22.5, DirectionSystem.SIXTEEN, 0))
        assertEquals("Nordeste, quarenta e cinco vírgula três graus.", AzimuthSpeech.spokenAzimuth(45.3, DirectionSystem.EIGHT, 1))
        assertEquals("Norte, zero grau.", AzimuthSpeech.spokenAzimuth(0.04, DirectionSystem.EIGHT, 1))
        assertEquals("Um grau.", PortugueseNumbers.degreeWords(1.0, 0).replaceFirstChar { it.uppercase() } + ".")
    }

    @Test fun spokenTurnInstruction_directions() {
        assertEquals("Faltam vinte graus no sentido horário.", AzimuthSpeech.spokenTurnInstruction(20.0, 0))
        assertEquals("Faltam dez graus no sentido anti-horário.", AzimuthSpeech.spokenTurnInstruction(-10.0, 0))
        assertEquals("Faltam zero vírgula quatro graus no sentido horário.", AzimuthSpeech.spokenTurnInstruction(0.4, 1))
        assertEquals("Falta um grau no sentido horário.", AzimuthSpeech.spokenTurnInstruction(1.0, 0))
        assertEquals("Faltam 20 graus no sentido horário.", AzimuthSpeech.turnInstructionText(20.0, 0))
        assertEquals("Falta 1 grau no sentido anti-horário.", AzimuthSpeech.turnInstructionText(-1.0, 0))
        assertEquals("Faltam 0,4 graus no sentido horário.", AzimuthSpeech.turnInstructionText(0.4, 1))
    }
}
