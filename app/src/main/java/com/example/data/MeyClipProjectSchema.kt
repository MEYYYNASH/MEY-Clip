package com.example.data

import kotlinx.serialization.Serializable

@Serializable
enum class World3DPreset(
    val title: String,
    val titleKm: String,
    val cultureNote: String
) {
    KHMER_STILT_VILLAGE("Khmer Stilt Village", "ភូមិឈើបុរាណ", "Wooden stilt houses, sugar palms, clay water jar, banana leaf fore()"),
    RICE_PADDY_MORNING("Rice Paddy & Palms", "វាលស្រែព្រឹកព្រលឹម", "Dikes, golden rice clumps, morning mist & mountain horizon"),
    SCIENCE_LAB("Science Lab 3D", "មន្ទីរពិសោធន៍", "Lab benches, glowing beakers, glassware, fume hood & bright fill"),
    CAMBODIAN_STREET("1960s Phnom Penh Street", "ផ្លូវក្រុងភ្នំពេញ", "Shophouses, lantern awnings, flush sidewalk tiles & café bench"),
    ANGKOR_TEMPLE("Angkor Prasat Courtyard", "ប្រាសាទបុរាណ", "Laterite sandstone towers, naga balustrade & golden god-rays")
}

@Serializable
enum class MoodPreset(
    val label: String,
    val skyTopHex: Long,
    val skyBottomHex: Long,
    val groundHex: Long,
    val keyLightColorHex: Long,
    val keyIntensity: Float,
    val hemiIntensity: Float,
    val fogAlpha: Float
) {
    MORNING("Morning Sun", 0xFF7CC8F8, 0xFFE9F4FF, 0xFF7BA65C, 0xFFFFF4DC, 1.85f, 1.65f, 0.14f),
    DAY("Bright Day", 0xFF5FB4F2, 0xFFD9EEFF, 0xFF6F9F54, 0xFFFFFFFF, 1.95f, 1.70f, 0.10f),
    GOLDEN("Golden Hour", 0xFFF29D6B, 0xFFFFDFB5, 0xFF8C7B48, 0xFFFFC982, 1.75f, 1.55f, 0.18f),
    LAB("Crisp Lab", 0xFFBCD4E6, 0xFFEBF2F7, 0xFF96A2AE, 0xFFF6FAFF, 1.90f, 1.75f, 0.08f),
    DUSK("Vibrant Dusk", 0xFF474E8E, 0xFF9F7CB8, 0xFF46524C, 0xFFFFC599, 1.68f, 1.55f, 0.16f)
}

@Serializable
enum class OutfitPreset(val label: String, val shirtColorHex: Long, val pantsColorHex: Long, val accentHex: Long) {
    VILLAGER("Khmer Villager", 0xFF3E6F8C, 0xFF2B313F, 0xFFD4A34C),
    FARMER("Rice Farmer", 0xFF5E4B3C, 0xFF242830, 0xFFB8965A),
    SCIENTIST("Scientist Lab", 0xFFF4F6FA, 0xFF354259, 0xFF38BDF8),
    DOCTOR("Doctor", 0xFFEFF6FF, 0xFF2B4C59, 0xFF34D399),
    HOODIE("Creator Hoodie", 0xFF2A2E39, 0xFF181A20, 0xFFE6E6E6),
    KING_KM("Khmer Royal", 0xFF9E2A2B, 0xFF7D5A1C, 0xFFF4C542),
    ASTRONAUT("Astronaut", 0xFFF0F4F8, 0xFFCFD8E3, 0xFFF59E0B)
}

@Serializable
enum class ActorActionPreset(val label: String) {
    IDLE_ALIVE("Idle Alive"),
    WALK("Walk Cycle"),
    RUN("Run Cycle"),
    POINT("Point & Explain"),
    THINK("Think (Hand on Chin)"),
    EUREKA_HOP("Eureka Hop"),
    SHOCK("Surprise Shock"),
    SIT("Sit Grounded"),
    KNEEL("Kneel Action"),
    CROUCH("Crouch Inspect"),
    ANXIOUS_SEARCH("Anxious Search"),
    CROSS_ARMS("Cross Arms")
}

@Serializable
enum class ExpressionPreset(val label: String) {
    CURIOUS("Curious Open"),
    HAPPY_EYES("Happy ^ ^"),
    GRIN("Warm Grin"),
    OOH("Amazed Ooh"),
    WORRIED("Worried"),
    SCREAM("Big Shock")
}

@Serializable
enum class CameraMoveType(val label: String, val frameHeightM: Float, val lensMm: Int, val pitchDeg: Float) {
    ESTABLISHING("Establishing EWS", 8.2f, 24, 14f),
    WIDE_STORY("Wide Story WS", 5.2f, 28, 6f),
    FULL_ACTION("Full Action FS", 4.4f, 35, 4f),
    PUSH_IN("Push-In MCU", 3.6f, 50, 2f),
    HERO_LOW("Hero Low Angle", 4.2f, 24, -16f),
    HIGH_ANGLE("High Angle", 5.6f, 28, 36f),
    ORBIT("Orbit Around Hero", 4.6f, 35, 6f),
    OVER_SHOULDER("OTS Look-At", 3.8f, 50, 4f),
    DOLLY_ZOOM("Dolly Zoom Shock", 3.4f, 70, 0f),
    SNAP_ZOOM("Snap Zoom Reveal", 3.2f, 65, 0f),
    CRANE_UP("Crane Up Ending", 6.8f, 28, 22f),
    DUTCH("Dutch Tilt Tension", 4.0f, 32, 8f)
}

@Serializable
data class ScriptBeatLine(
    val id: String,
    val startSec: Float,
    val endSec: Float,
    val khmerText: String,
    val keyWordHighlight: String = "",
    val heroAction: ActorActionPreset = ActorActionPreset.POINT,
    val heroExpression: ExpressionPreset = ExpressionPreset.CURIOUS,
    val cameraMove: CameraMoveType = CameraMoveType.FULL_ACTION,
    val sfxId: String = "tap",
    val badgeText: String = "",
    val counterTarget: Int? = null
)

@Serializable
data class CharacterSpec(
    val name: String = "Sokha",
    val outfit: OutfitPreset = OutfitPreset.VILLAGER,
    val skinToneIndex: Int = 1,
    val hairStyleIndex: Int = 0,
    val heightMeters: Float = 1.7f,
    val crowdCount: Int = 3
)

@Serializable
data class TimelineProject(
    val id: String = "proj_moon_kh",
    val title: String = "តើមានអ្វីកើតឡើងបើគ្មានព្រះចន្ទ?",
    val slug: String = "what-if-no-moon",
    val worldPreset: World3DPreset = World3DPreset.KHMER_STILT_VILLAGE,
    val moodPreset: MoodPreset = MoodPreset.GOLDEN,
    val enableGodRays: Boolean = true,
    val enableForegroundLeaves: Boolean = true,
    val enableWordSubtitles: Boolean = true,
    val useKoulenFont: Boolean = true,
    val customVoicePath: String? = null,
    val customVoiceLabel: String? = null,
    val waveformPeaks: List<Float> = emptyList(),
    val hero: CharacterSpec = CharacterSpec(),
    val beats: List<ScriptBeatLine> = defaultMoonExplainerBeats()
) {
    val totalDurationSec: Float
        get() = (beats.maxOfOrNull { it.endSec } ?: 12f).coerceIn(3f, 90f)

    companion object {
        fun defaultMoonExplainerBeats(): List<ScriptBeatLine> = listOf(
            ScriptBeatLine(
                id = "s01",
                startSec = 0.0f,
                endSec = 2.8f,
                khmerText = "តើអ្នកធ្លាប់គិតទេ បើព្រះចន្ទបាត់ភ្លាម?",
                keyWordHighlight = "ព្រះចន្ទបាត់ភ្លាម",
                heroAction = ActorActionPreset.THINK,
                heroExpression = ExpressionPreset.CURIOUS,
                cameraMove = CameraMoveType.ESTABLISHING,
                sfxId = "sting_gong",
                badgeText = "១០០% វិទ្យាសាស្ត្រ",
                counterTarget = 384400
            ),
            ScriptBeatLine(
                id = "s02",
                startSec = 2.8f,
                endSec = 5.6f,
                khmerText = "រលកសមុទ្រនឹងស្រកចុះជាងពាក់កណ្តាលភ្លាមៗ",
                keyWordHighlight = "ស្រកចុះ",
                heroAction = ActorActionPreset.SHOCK,
                heroExpression = ExpressionPreset.OOH,
                cameraMove = CameraMoveType.DOLLY_ZOOM,
                sfxId = "impact_thunder",
                badgeText = "រលក -៧៥%"
            ),
            ScriptBeatLine(
                id = "s03",
                startSec = 5.6f,
                endSec = 8.4f,
                khmerText = "ថ្ងៃនៅលើផែនដីនឹងវិលលឿនខ្លាំងត្រឹមប្រាំមួយម៉ោង",
                keyWordHighlight = "ប្រាំមួយម៉ោង",
                heroAction = ActorActionPreset.RUN,
                heroExpression = ExpressionPreset.SCREAM,
                cameraMove = CameraMoveType.DUTCH,
                sfxId = "riser_ghost",
                counterTarget = 6
            ),
            ScriptBeatLine(
                id = "s04",
                startSec = 8.4f,
                endSec = 11.5f,
                khmerText = "អរគុណព្រះចន្ទដែលរក្សាលំនឹងជីវិតយើង!",
                keyWordHighlight = "រក្សាលំនឹង",
                heroAction = ActorActionPreset.EUREKA_HOP,
                heroExpression = ExpressionPreset.HAPPY_EYES,
                cameraMove = CameraMoveType.CRANE_UP,
                sfxId = "ambience_night",
                badgeText = "MEY-CLIP"
            )
        )

        fun defaultScienceLabProject(): TimelineProject = TimelineProject(
            id = "proj_lab_km",
            title = "ហេតុអ្វីទឹកកកអណ្តែតលើទឹក?",
            slug = "why-ice-floats",
            worldPreset = World3DPreset.SCIENCE_LAB,
            moodPreset = MoodPreset.LAB,
            hero = CharacterSpec(
                name = "Dr. Dara",
                outfit = OutfitPreset.SCIENTIST,
                skinToneIndex = 0,
                hairStyleIndex = 1,
                crowdCount = 2
            ),
            beats = listOf(
                ScriptBeatLine(
                    id = "s01",
                    startSec = 0.0f,
                    endSec = 3.0f,
                    khmerText = "ហេតុអ្វីទឹកកករឹងមិនលិចចុះបាតកែវ?",
                    keyWordHighlight = "មិនលិចចុះ",
                    heroAction = ActorActionPreset.POINT,
                    heroExpression = ExpressionPreset.CURIOUS,
                    cameraMove = CameraMoveType.ESTABLISHING,
                    sfxId = "sting_gong",
                    badgeText = "០°C ពិសោធន៍"
                ),
                ScriptBeatLine(
                    id = "s02",
                    startSec = 3.0f,
                    endSec = 6.2f,
                    khmerText = "ពេលត្រជាក់ ម៉ូលេគុលទឹករីកមាឌធំជាងមុនប្រាំបួនភាគរយ",
                    keyWordHighlight = "រីកមាឌធំ",
                    heroAction = ActorActionPreset.EUREKA_HOP,
                    heroExpression = ExpressionPreset.OOH,
                    cameraMove = CameraMoveType.HERO_LOW,
                    sfxId = "impact_thunder",
                    counterTarget = 9
                ),
                ScriptBeatLine(
                    id = "s03",
                    startSec = 6.2f,
                    endSec = 9.5f,
                    khmerText = "ដង់ស៊ីតេស្រាលជាងទឹកធម្មតា ទើបវាអណ្តែតបាន!",
                    keyWordHighlight = "អណ្តែតបាន",
                    heroAction = ActorActionPreset.WALK,
                    heroExpression = ExpressionPreset.HAPPY_EYES,
                    cameraMove = CameraMoveType.ORBIT,
                    sfxId = "ambience_night",
                    badgeText = "0.92 g/cm³"
                )
            )
        )
    }
}
