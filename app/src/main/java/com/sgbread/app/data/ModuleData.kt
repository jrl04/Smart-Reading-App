package com.sgbread.app.data

data class ActivityInfo(
    val id: String,
    val title: String,
    val description: String,
    val route: String
)

data class ModuleInfo(
    val id: String,
    val number: Int,
    val title: String,
    val icon: FarmIconKey,
    val activities: List<ActivityInfo>
)

object Modules {

    val module1 = ModuleInfo(
        id = "module1",
        number = 1,
        title = "Letter Recognition",
        icon = FarmIconKey.SPROUT_SEED,
        activities = listOf(
            ActivityInfo("m1a1", "Trace the Letter", "Trace the uppercase and lowercase letter together", "trace_letter"),
            ActivityInfo("m1a2", "Find the Letter", "Find all the matching letters and drop them in the basket", "letter_basket"),
            ActivityInfo("m1a3", "Match the Letters", "Match the uppercase letter with its lowercase letter", "match_case")
        )
    )

    val module2 = ModuleInfo(
        id = "module2",
        number = 2,
        title = "Phonics",
        icon = FarmIconKey.SPROUT_SPROUT,
        activities = listOf(
            ActivityInfo("m2a1", "Listen and Match the Sound", "Listen to the sound, then tap the matching letter", "listen_match"),
            ActivityInfo("m2a2", "Match the Letter and Sound", "Drag a line from each letter to its sound", "tap_letter"),
            ActivityInfo("m2a3", "Find the Sound", "Listen and find the letter that makes the sound", "letter_hunt")
        )
    )

    val module3 = ModuleInfo(
        id = "module3",
        number = 3,
        title = "Blending (CVC Words)",
        icon = FarmIconKey.SPROUT_GROWING,
        activities = listOf(
            ActivityInfo("m3a2", "Complete the Word", "Choose the missing beginning or ending letter", "missing_letter"),
            ActivityInfo("m3a3", "Blend and Read", "Listen, blend the sounds, choose the word", "blend_read"),
            ActivityInfo("m3a1", "Match the Picture and Word", "Look at the picture and choose the correct word", "picture_word_match_cvc")
        )
    )

    val module4 = ModuleInfo(
        id = "module4",
        number = 4,
        title = "Consonant & Vowel Digraphs",
        icon = FarmIconKey.SPROUT_FLOWERING,
        activities = listOf(
            ActivityInfo("m4a1", "Listen and Match the Digraph", "Listen to the sound and tap the matching digraph", "digraph_build"),
            ActivityInfo("m4a2", "Match the Picture and Word", "Look at the picture and choose the correct spelling", "picture_word_match"),
            ActivityInfo("m4a3", "Digraph Hunt", "Listen and find the digraph that makes the sound", "digraph_hunt")
        )
    )

    val all = listOf(module1, module2, module3, module4)

    fun totalActivityCount(): Int = all.sumOf { it.activities.size }
}
