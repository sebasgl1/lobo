package io.github.sebasgl1.lobo

// Generado por tools/arte_preview.py desde tools/arte_roles.json: no editar a mano.

internal object RoleArtData {
    enum class Tone { FG, MOON, ACCENT, DARK }
    class Part(val tone: Tone, val d: String, val stroke: Float = 0f)
    val parts: Map<Role, List<Part>> = mapOf(
        Role.LOBO to listOf(Part(Tone.MOON, "M70 30 m-16 0 a16 16 0 1 0 32 0 a16 16 0 1 0 -32 0 Z"), Part(Tone.FG, "M21 15 L37 23 L42 22 L46 17 L50 7 L54 22 L58 30 L62 40 L66 51 L71 62 L76 75 L78 90 L24 90 L27 80 L31 75 L27 71 L33 65 L29 60 L34 54 L34 46 L30 37 L26 29 L19 20 Z"), Part(Tone.DARK, "M40 27 m-2 0 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0 Z")),
        Role.ALDEANO to listOf(Part(Tone.FG, "M30 90 C30 70 39 60 50 60 C61 60 70 70 70 90 Z"), Part(Tone.FG, "M50 38 m-10 0 a10 10 0 1 0 20 0 a10 10 0 1 0 -20 0 Z"), Part(Tone.ACCENT, "M20 36 Q50 26 80 36 Q50 44 20 36 Z"), Part(Tone.ACCENT, "M37 34 Q38 20 50 20 Q62 20 63 34 Z"), Part(Tone.FG, "M73.5 40 H76.5 V86 H73.5 Z"), Part(Tone.FG, "M68 26 V40 H82 V26 H79.5 V37 H76.2 V26 H73.8 V37 H70.5 V26 Z")),
        Role.VIDENTE to listOf(Part(Tone.ACCENT, "M50 46 m-24 0 a24 24 0 1 0 48 0 a24 24 0 1 0 -48 0 Z"), Part(Tone.FG, "M34 46 Q50 32 66 46 Q50 60 34 46 Z"), Part(Tone.DARK, "M50 46 m-5.5 0 a5.5 5.5 0 1 0 11 0 a5.5 5.5 0 1 0 -11 0 Z"), Part(Tone.FG, "M38 32 m-3 0 a3 3 0 1 0 6 0 a3 3 0 1 0 -6 0 Z"), Part(Tone.FG, "M30 86 L35 72 L65 72 L70 86 Z")),
        Role.DOCTOR to listOf(Part(Tone.FG, "M41 18 H59 V41 H82 V59 H59 V82 H41 V59 H18 V41 H41 Z"), Part(Tone.ACCENT, "M50 60 C38 51 40 41 46 41 C48.5 41 50 43 50 45 C50 43 51.5 41 54 41 C60 41 62 51 50 60 Z")),
        Role.CAZADOR to listOf(Part(Tone.FG, "M34 16 Q80 50 34 84", 5.0f), Part(Tone.FG, "M34 16 L34 84", 1.6f), Part(Tone.ACCENT, "M18 50 L76 50", 3.2f), Part(Tone.ACCENT, "M88 50 L74 42 L74 58 Z"), Part(Tone.ACCENT, "M24 50 L16 42 M24 50 L16 58", 3.2f)),
        Role.TESTIGO to listOf(Part(Tone.ACCENT, "M50 14 C60 26 60 36 50 42 C40 36 40 26 50 14 Z"), Part(Tone.FG, "M50 26 C54 31 54 36 50 39 C46 36 46 31 50 26 Z"), Part(Tone.FG, "M40 46 H60 V82 H40 Z"), Part(Tone.ACCENT, "M26 82 H74 Q74 90 66 90 H34 Q26 90 26 82 Z")),
        Role.SABOTEADOR to listOf(Part(Tone.FG, "M45 42 H55 V74 L50 88 L45 74 Z"), Part(Tone.ACCENT, "M32 36 H68 V43 H32 Z"), Part(Tone.ACCENT, "M46 20 H54 V36 H46 Z"), Part(Tone.ACCENT, "M50 17 m-5 0 a5 5 0 1 0 10 0 a5 5 0 1 0 -10 0 Z")),
        Role.BUFON to listOf(Part(Tone.FG, "M27 72 Q22 46 12 34 Q34 36 42 58 Q44 34 50 16 Q56 34 58 58 Q66 36 88 34 Q78 46 73 72 Z"), Part(Tone.ACCENT, "M25 70 H75 V82 H25 Z"), Part(Tone.ACCENT, "M12 34 m-5 0 a5 5 0 1 0 10 0 a5 5 0 1 0 -10 0 Z"), Part(Tone.ACCENT, "M50 16 m-5 0 a5 5 0 1 0 10 0 a5 5 0 1 0 -10 0 Z"), Part(Tone.ACCENT, "M88 34 m-5 0 a5 5 0 1 0 10 0 a5 5 0 1 0 -10 0 Z")),
    )
}
