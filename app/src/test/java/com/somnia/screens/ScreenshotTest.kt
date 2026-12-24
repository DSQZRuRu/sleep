package com.somnia.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.somnia.SomniaApp
import com.somnia.data.db.EpochEntity
import com.somnia.data.db.ProfileEntity
import com.somnia.data.db.SleepSessionEntity
import com.somnia.data.repository.Clock
import com.somnia.domain.sleep.NightSimulator
import com.somnia.ui.navigation.SomniaRoot
import com.somnia.ui.theme.SomniaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.os.Looper

/**
 * Captures d'écran de l'app avec des données de démonstration (3 semaines de nuits simulées).
 * Lancé seulement avec -Pscreens : les images servent à revoir l'interface, pas à comparer.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<SomniaApp>()

    private fun seed(revealLast: Boolean = false, nights: Int = 21) = runBlocking {
        val c = app.container
        c.profileRepository.save(ProfileEntity(onboardingDone = true, targetWakeMin = 7 * 60 + 30, nightsLearned = 12))
        val today = Clock.today()
        for (d in nights downTo 1) {
            if (d == 9 || d == 15) continue // quelques nuits non suivies
            val bedMin = 23 * 60 + listOf(-20, 0, 10, 35, -5, 50, 15)[d % 7]
            val start = Clock.startOfDayMillis(today - d) + bedMin * 60_000L
            val minutes = listOf(450, 480, 420, 510, 465, 390, 495)[d % 7]
            val id = c.database.sleepDao().insertSession(
                SleepSessionEntity(startTime = start, targetBedMin = 23 * 60, targetWakeMin = 7 * 60 + 30),
            )
            NightSimulator.generate(start, minutes).forEach {
                c.database.sleepDao().insertEpoch(EpochEntity(sessionId = id, timestamp = it.timestamp, motionCount = it.motionCount))
            }
            c.nightProcessor.finalizeSensorSession(id, start + minutes * 60_000L, detectEarlierSleep = false)
            // Quelques réveils, de causes variées.
            val ep = c.sleepRepository.epochs(id); val awake = com.somnia.domain.sleep.SleepStage.AWAKE.code
            c.database.sleepDao().updateEpochs(
                (if (d % 2 == 0) ep.subList(120, 128).map { it.copy(stage = awake, phoneUsed = true) } else emptyList()) +
                    (if (d % 3 == 0) ep.subList(210, 214).map { it.copy(stage = awake, loudEvents = 2) } else emptyList()) +
                    ep.subList(300, 302).map { it.copy(stage = awake, motionCount = 30f) })
            if (!(revealLast && d == 1)) c.sleepRepository.markRewardsSeen(id)
            if (d % 3 != 0) c.nightProcessor.setMorningRating(id, listOf(3, 4, 5, 2, 4)[d % 5])
        }
        c.gameRepository.addStardust(400)
    }

    private fun settle(ms: Long = 1500) {
        repeat(6) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(ms / 6)
            compose.mainClock.advanceTimeBy(ms / 6)
        }
    }

    /** Chargement asynchrone et animations : on attend un texte plutôt qu'une durée fixe. */
    private fun waitFor(text: String) {
        repeat(80) { if (compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isEmpty()) settle(300) }
    }

    private fun shot(name: String) {
        settle()
        compose.onRoot().captureRoboImage("build/screens/$name.png")
    }

    private fun tab(label: String) {
        compose.onAllNodesWithText(label)[0].performClick()
        settle()
    }

    private fun tour(prefix: String, nights: Int = 21, fontScale: Float = 1f) {
        seed(nights = nights)
        clockAt(if (prefix == "new" || prefix == "small") 60 else 600) // clair pour les uns, sombre pour les autres
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale),
            ) { SomniaTheme { SomniaRoot(app.container) } }
        }
        settle(3000)
        shot("${prefix}_1_home")
        tab("Stats"); shot("${prefix}_2_history")
        if (prefix != "new") {
            // Petit écran : le graphique est sous la ligne de flottaison, donc pas encore composé.
            if (prefix != "small") {
            compose.onNodeWithContentDescription("Durée de sommeil", substring = true).performTouchInput { click(center) }
            shot("${prefix}_2a_picked")
            compose.onAllNodesWithText("Horaires")[0].performClick(); shot("${prefix}_2b_schedule")
            compose.onAllNodesWithText("Score")[0].performClick(); shot("${prefix}_2c_score")
            }
            tab("Calendrier"); shot("${prefix}_2d_calendar")
            tab("Analyses"); shot("${prefix}_2e_analysis")
        }
        tab("Carnet"); shot("${prefix}_3_journal")
        if (prefix == "tall") {
            compose.onAllNodesWithText("Dormouflon")[0].performClick(); settle(); shot("tall_3b_sheet")
            compose.onAllNodesWithText("Fermer")[0].performClick(); settle()
        }
        tab("Aventure"); shot("${prefix}_3c_adventure")
        compose.onAllNodesWithText("Trésors", substring = true)[0].performClick(); shot("${prefix}_3d_treasures")
        tab("Coach"); shot("${prefix}_4_coach")
        tab("Programmes"); shot("${prefix}_4b_programs")
        if (prefix != "small") {
            compose.onAllNodesWithText("Commencer ce soir")[0].performClick(); shot("${prefix}_4c_started")
        }
        tab("Conseils"); shot("${prefix}_4d_tips")
        if (prefix == "tall") {
            // Écran haut seulement : sur l'écran de téléphone, défiler jusqu'à la tuile bloquait le test.
            tab("Nuit")
            compose.onAllNodesWithText("Décor")[0].performClick(); settle(); shot("${prefix}_5_room")
            for ((i, s) in listOf("Couette", "Veilleuse", "Tapis", "Tenue de Brumi").withIndex()) {
                compose.onAllNodesWithText(s)[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); settle(); shot("${prefix}_5${'b' + i}_decor")
            }
        }
    }

    /** Écran de nuit (suivi en cours). */
    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun night() {
        seed()
        compose.mainClock.autoAdvance = false
        val now = System.currentTimeMillis()
        com.somnia.ui.theme.SomniaColors.light = false // comme dans l'app : écran de nuit toujours sombre
        compose.setContent {
            SomniaTheme(night = true) {
                com.somnia.ui.tracking.TrackingScreen(
                    com.somnia.tracking.TrackingStatus(running = true, startedAt = now - 95 * 60_000L, alarmAt = now + 6 * 3_600_000L),
                    com.somnia.domain.game.CompanionStage.GROWN,
                    listOf("dormouflon", "abyssin", "mousselin").mapNotNull { com.somnia.domain.game.DreamCreatureCatalog.byId(it) },
                )
            }
        }
        shot("phone_6_night")
    }

    /** Matin : révélation de la nuit et de ses récompenses. */
    @Test @Config(qualifiers = "w400dp-h2400dp-mdpi")
    fun morning() {
        seed(revealLast = true)
        compose.mainClock.autoAdvance = false
        compose.setContent { SomniaTheme { SomniaRoot(app.container) } }
        waitFor("Commencer la journée")
        settle(3000)
        shot("tall_7_morning")
    }

    /** Bilan de la semaine passée. */
    @Test @Config(qualifiers = "w400dp-h1100dp-xhdpi")
    fun recap() {
        seed()
        compose.mainClock.autoAdvance = false
        compose.setContent { SomniaTheme { com.somnia.ui.recap.RecapScreen(androidx.compose.runtime.remember { com.somnia.ui.recap.RecapViewModel(app.container, 0) }) {} } }
        waitFor("Cap pour la suite"); settle(3000); shot("recap")
    }

    /** Journal des rêves. */
    @Test @Config(qualifiers = "w400dp-h1100dp-xhdpi")
    fun dreams() {
        seed()
        compose.mainClock.autoAdvance = false
        compose.setContent { SomniaTheme { com.somnia.ui.dreams.DreamJournalScreen(app.container.sleepRepository.history, {}) {} } }
        waitFor("Calendrier des nuits"); settle(); shot("dreams")
    }

    /** « Tout afficher » : toutes les récompenses et le journal d'un coup. */
    @Test @Config(qualifiers = "w400dp-h2400dp-mdpi")
    fun morningSkip() {
        seed(revealLast = true)
        clockAt(960)
        compose.mainClock.autoAdvance = false
        compose.setContent { SomniaTheme { SomniaRoot(app.container) } }
        waitFor("Tout afficher")
        compose.onAllNodesWithText("Tout afficher")[0].performClick()
        settle(3000)
        shot("tall_7b_morning_all")
        compose.onAllNodesWithText("Voir le calcul")[0].performClick()
        settle()
        shot("tall_7c_morning_detail")
    }

    /** Le premier coup d'œil au réveil, sur un écran normal, à l'aube et sur la plage. */
    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun morningPhone() {
        seed(revealLast = true)
        clockAt(1440 - 470)
        runBlocking { app.container.gameRepository.buyAndPlace("scape_beach") }
        compose.mainClock.autoAdvance = false
        compose.setContent { SomniaTheme { SomniaRoot(app.container) } }
        waitFor("Commencer la journée")
        settle(3000)
        shot("phone_7_morning")
    }

    @Test @Config(qualifiers = "w340dp-h640dp-xhdpi")
    fun morningSmall() {
        seed(revealLast = true)
        clockAt(-60)
        compose.mainClock.autoAdvance = false
        compose.setContent { SomniaTheme { SomniaRoot(app.container) } }
        waitFor("Commencer la journée")
        settle(3000)
        shot("small_7_morning")
    }

    /** L'accueil à chaque moment de la journée : l'heure du lever est décalée pour simuler l'horloge. */
    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun evening() = homeAt("phone_9_evening", minutesToBed = 60)

    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun day() = homeAt("phone_9_day", minutesToBed = 600)

    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun dawn() = homeAt("phone_9_dawn", minutesToBed = 1440 - 470)

    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun lateNight() = homeAt("phone_9_late", minutesToBed = -60)

    @Test @Config(qualifiers = "w340dp-h640dp-xhdpi")
    fun daySmall() = homeAt("small_9_day", minutesToBed = 600, scale = 1.3f)

    /** Décale le rythme de l'utilisateur pour être à [minutesToBed] du coucher (l'heure de la machine de CI varie). */
    private fun clockAt(minutesToBed: Int) = runBlocking {
        val now = Clock.minuteOfDay(System.currentTimeMillis())
        app.container.profileRepository.update {
            it.copy(targetWakeMin = com.somnia.domain.sleep.TimeMath.normalize(now + minutesToBed + it.preferredCycles * it.cycleMin + it.latencyMin))
        }
    }

    private fun homeAt(name: String, minutesToBed: Int, scale: Float = 1f, scape: String? = null, later: Boolean = false) {
        seed(nights = 8)
        clockAt(minutesToBed)
        runBlocking {
            app.container.gameRepository.owned.first().take(3).forEachIndexed { i, c -> app.container.gameRepository.equip(c.creature.id, i) }
            scape?.let { org.junit.Assert.assertNull(app.container.gameRepository.buyAndPlace(it)) }
        }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale),
            ) { SomniaTheme { SomniaRoot(app.container) } }
        }
        settle(3000)
        shot(name)
        if (later) { compose.mainClock.advanceTimeBy(9_000); shot("${name}_later") }
    }

    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun beach() = homeAt("scape_beach", minutesToBed = 600, scape = "scape_beach", later = true)

    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun beachDusk() = homeAt("scape_beach_dusk", minutesToBed = 60, scape = "scape_beach")

    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun forest() = homeAt("scape_forest", minutesToBed = 600, scape = "scape_forest")

    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun forestNight() = homeAt("scape_forest_night", minutesToBed = -60, scape = "scape_forest")

    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun snow() = homeAt("scape_snow", minutesToBed = 600, scape = "scape_snow")

    /** Suivi automatique en attente, la nuit, sous l'aurore. */
    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun autoSnowNight() {
        val now = System.currentTimeMillis()
        com.somnia.tracking.TrackingState.set(com.somnia.tracking.TrackingStatus(running = true, auto = true, startedAt = now, alarmAt = now + 7 * 3_600_000L))
        try { homeAt("scape_snow_auto", minutesToBed = -60, scape = "scape_snow") }
        finally { com.somnia.tracking.TrackingState.set(com.somnia.tracking.TrackingStatus()) }
    }

    /** Tisanière : panier à moitié plein, puis infusion préparée. */
    @Test @Config(qualifiers = "w400dp-h1500dp-mdpi")
    fun tea() {
        val now = System.currentTimeMillis()
        val start = com.somnia.domain.game.Tea.start(com.somnia.domain.game.TeaState(), now - 7 * 3_600_000L).copy(
            pantry = com.somnia.domain.game.Ingredient.entries.associateWith { 4 - it.ordinal }, known = mapOf("pre" to 4, "goutte" to 1),
        )
        val state = androidx.compose.runtime.mutableStateOf(start)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SomniaTheme {
                Column(Modifier.padding(16.dp)) {
                    com.somnia.ui.home.TeaRoom(com.somnia.ui.home.TeaUi(state.value, listOf(null, com.somnia.domain.sleep.SleepType.LIGHT)), now, 100L, true, onCollect = {},
                        onBrew = { com.somnia.domain.game.Tea.brew(state.value, it, 100L)?.let { (s, r) -> state.value = s; r } })
                }
            }
        }
        settle(); shot("tea_1")
        compose.onNodeWithContentDescription("Ajouter Lavande", substring = true).performClick(); settle(300)
        compose.onNodeWithContentDescription("Ajouter Lavande", substring = true).performClick(); settle(300)
        compose.onNodeWithContentDescription("Ajouter Miel", substring = true).performClick(); settle(300)
        shot("tea_2_pot")
        compose.onAllNodesWithText("Infuser")[0].performClick(); settle(); shot("tea_3_served")
        org.junit.Assert.assertEquals("velours", state.value.brews[100L]?.recipeId)
    }

    /** La créature suivie guette au bord du pré. */
    @Test @Config(qualifiers = "w400dp-h500dp-xhdpi") fun lurk() = lurkAt("lurk", com.somnia.domain.sleep.DayPhase.DAY)
    @Test @Config(qualifiers = "w400dp-h500dp-xhdpi") fun lurkNight() = lurkAt("lurk_night", com.somnia.domain.sleep.DayPhase.NIGHT)

    @Test @Config(qualifiers = "w400dp-h500dp-xhdpi") fun garlandGlow() = lurkAt("garland_lueurs", com.somnia.domain.sleep.DayPhase.NIGHT, "lueurs", com.somnia.domain.game.Season.AUTUMN)
    @Test @Config(qualifiers = "w400dp-h500dp-xhdpi") fun garlandSpring() = lurkAt("garland_eveil", com.somnia.domain.sleep.DayPhase.DAY, "eveil", com.somnia.domain.game.Season.SPRING)
    @Test @Config(qualifiers = "w400dp-h500dp-xhdpi") fun garlandSummer() = lurkAt("garland_courtes", com.somnia.domain.sleep.DayPhase.DAY, "courtes", com.somnia.domain.game.Season.SUMMER)
    @Test @Config(qualifiers = "w400dp-h500dp-xhdpi") fun autumnDay() = lurkAt("season_autumn", com.somnia.domain.sleep.DayPhase.DAY, null, com.somnia.domain.game.Season.AUTUMN)
    @Test @Config(qualifiers = "w400dp-h500dp-xhdpi") fun forestAutumn() = lurkAt("season_forest_autumn", com.somnia.domain.sleep.DayPhase.DAY, null, com.somnia.domain.game.Season.AUTUMN, com.somnia.ui.game.Landscape.FOREST)

    private fun lurkAt(name: String, phase: com.somnia.domain.sleep.DayPhase, event: String? = "givres",
        season: com.somnia.domain.game.Season = com.somnia.domain.game.Season.WINTER, scape: com.somnia.ui.game.Landscape = com.somnia.ui.game.Landscape.MEADOW) {
        com.somnia.ui.theme.SomniaColors.light = phase == com.somnia.domain.sleep.DayPhase.DAY
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SomniaTheme {
                val shore = androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
                com.somnia.ui.game.DreamScape(mapOf(phase to 1f), scape, Modifier.fillMaxSize(), shore, season)
                com.somnia.ui.home.MeadowScene(com.somnia.domain.game.CompanionStage.YOUNG, com.somnia.domain.game.CompanionMood.CALM, emptyList(), 1, null,
                    20 * 60, 7 * 60, 23 * 60, 0, "Bonsoir !", scape, { shore.floatValue = it }, emptyList(), emptyList(), {}, {},
                    lurking = com.somnia.domain.game.DreamCreatureCatalog.byId("mousselin"), eventId = event)
            }
        }
        settle(3000); settle(1000); shot(name)
    }

    /** Traces du soir : suivre la première. */
    @Test @Config(qualifiers = "w400dp-h820dp-xhdpi")
    fun tracks() {
        val owned = setOf("dormouflon", "abyssin")
        val ui = androidx.compose.runtime.mutableStateOf(com.somnia.ui.home.TracksUi(com.somnia.domain.game.Tracks.forEvening(20_003L, owned), owned +
            com.somnia.domain.game.Tracks.forEvening(20_003L, owned)[1].creature.id))
        compose.mainClock.autoAdvance = false
        compose.setContent { SomniaTheme { Column(Modifier.padding(16.dp)) { com.somnia.ui.home.TracksSheet(ui.value, true) { ui.value = ui.value.copy(followed = it) } } } }
        settle(); compose.onAllNodesWithText("Trace inconnue")[0].performClick(); settle(); shot("tracks")
        org.junit.Assert.assertEquals(ui.value.tracks[0].creature.id, ui.value.followed)
    }

    /** Carte de l'expédition au départ, en route et terminée. */
    @Test @Config(qualifiers = "w400dp-h820dp-xhdpi")
    fun map() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SomniaTheme {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    com.somnia.ui.journal.DreamMap(0, 0, com.somnia.domain.game.CompanionStage.EGG, {})
                    com.somnia.ui.journal.DreamMap(3, 5, com.somnia.domain.game.CompanionStage.YOUNG, {})
                    com.somnia.ui.journal.DreamMap(6, 2, com.somnia.domain.game.CompanionStage.ASTRAL, {})
                }
            }
        }
        settle(); shot("map")
    }

    /** Détail d'une nuit : phases, causes des réveils, fiabilité. */
    @Test @Config(qualifiers = "w400dp-h1700dp-mdpi")
    fun detail() {
        seed(nights = 3)
        val id = runBlocking { app.container.sleepRepository.history.first().first().id }
        compose.mainClock.autoAdvance = false
        // Trois réveils de causes différentes.
        runBlocking {
            val ep = app.container.sleepRepository.epochs(id)
            val awake = com.somnia.domain.sleep.SleepStage.AWAKE.code
            app.container.database.sleepDao().updateEpochs(ep.subList(120, 126).map { it.copy(stage = awake, phoneUsed = true) } +
                ep.subList(210, 213).map { it.copy(stage = awake, loudEvents = 2) } + ep.subList(300, 304).map { it.copy(stage = awake, motionCount = 30f) } +
                (ep.subList(60, 85) + ep.subList(240, 262)).map { it.copy(snoreLike = true) })
            val s = app.container.sleepRepository.session(id)!!
            app.container.database.sleepDao().updateSession(s.copy(micEnabled = true, snoreMinutes = 47, awakenings = 3))
        }
        val vm = com.somnia.ui.history.NightDetailViewModel(app.container, id)
        compose.setContent { SomniaTheme { com.somnia.ui.history.NightDetailScreen(vm, onBack = {}) } }
        waitFor("Réveils de la nuit")
        settle(); shot("detail_1")
        compose.onAllNodesWithText("Corriger les heures")[0].performClick(); settle(); shot("detail_2_edit")
    }

    /** Contenu des feuilles de l'accueil (la feuille elle-même est une autre fenêtre, hors capture). */
    @Test @Config(qualifiers = "w400dp-h2200dp-mdpi")
    fun sheets() {
        seed()
        compose.mainClock.autoAdvance = false
        val vm = com.somnia.ui.home.HomeViewModel(app.container)
        compose.setContent {
            SomniaTheme {
                val ui = vm.ui.collectAsState().value
                val quests = vm.quests.collectAsState().value
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    com.somnia.ui.home.QuestsCard(quests, onClaim = {}, onChest = {})
                    com.somnia.ui.game.DreamWheelCard(true, onSpin = { 0 })
                    com.somnia.ui.home.DayJournal(vm, ui, onOpenTip = {})
                }
            }
        }
        settle(3000)
        shot("tall_12_sheets")
    }

    /** Petit téléphone et texte agrandi (réglage d'accessibilité). */
    @Test @Config(qualifiers = "w340dp-h4200dp-mdpi")
    fun small() = tour("small", fontScale = 1.3f)

    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun ritual() = ritualTour("phone", 1f)

    @Test @Config(qualifiers = "w340dp-h640dp-xhdpi")
    fun ritualSmall() = ritualTour("small", 1.3f)

    /** Rituel du soir, ouvert en plein jour : il doit être sombre, et la respiration compter une fois finie. */
    private fun ritualTour(prefix: String, scale: Float) {
        seed(nights = 8)
        clockAt(600)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale),
            ) { SomniaTheme { SomniaRoot(app.container) } }
        }
        settle(3000)
        com.somnia.ui.navigation.PendingNav.target.value = com.somnia.ui.navigation.PendingNav.RITUAL
        waitFor("On prépare la chambre")
        compose.onNodeWithText("Lumières tamisées").performClick()
        shot("${prefix}_12_ritual_room")
        tab("Continuer"); shot("${prefix}_12b_ritual_breathe")
        compose.onNodeWithText("3\u00A0min", substring = true).performClick()
        settle(); compose.mainClock.advanceTimeBy(2_000)
        shot("${prefix}_12c_ritual_running")
        org.junit.Assert.assertEquals(0L, app.container.reminderPrefs.lastRitualAt)
        compose.mainClock.advanceTimeBy(182_000)
        waitFor("Bravo")
        org.junit.Assert.assertTrue(app.container.reminderPrefs.ritualRecent())
        settle(3000)
        shot("${prefix}_12d_ritual_sleep")
    }

    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun wheel() = wheelShot("phone_11_wheel", 1f)

    @Test @Config(qualifiers = "w340dp-h640dp-xhdpi")
    fun wheelSmall() = wheelShot("small_11_wheel", 1.3f)

    /** Molette : toucher la rangée suivante puis valider doit renvoyer l'heure affichée. */
    private fun wheelShot(name: String, scale: Float) {
        var result = -1
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale),
            ) {
                SomniaTheme { com.somnia.ui.components.TimeWheelCard("Heure du réveil", 7 * 60 + 33, onDismiss = {}) { result = it } }
            }
        }
        settle()
        shot(name)
        compose.onAllNodesWithText("Valider")[0].performClick(); settle()
        org.junit.Assert.assertEquals(7 * 60 + 33, result)
        compose.onNodeWithContentDescription("Heures").performTouchInput { click(androidx.compose.ui.geometry.Offset(centerX, height * 0.7f)) }
        settle(3000)
        compose.onNodeWithContentDescription("Minutes").performTouchInput { swipeUp(durationMillis = 100) }
        settle(6000)
        compose.onAllNodesWithText("Valider")[0].performClick(); settle()
        org.junit.Assert.assertEquals("heure suivante", 8, result / 60)
        org.junit.Assert.assertTrue("minutes : ${result % 60}", result % 60 != 33)
    }

    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun alarm() = alarmShot("phone_10_alarm", 1f)

    @Test @Config(qualifiers = "w340dp-h640dp-xhdpi")
    fun alarmSmall() = alarmShot("small_10_alarm", 1.3f)

    private fun alarmShot(name: String, scale: Float) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, scale),
            ) {
                SomniaTheme(night = true) {
                    com.somnia.ui.alarm.AlarmScreen("07:30", "Jeudi 24 décembre", com.somnia.domain.game.CompanionStage.GROWN,
                        test = false, nap = false, onUp = {}, onSnooze = {}, onBackToSleep = {})
                }
            }
        }
        shot(name)
    }

    /** Nouvel utilisateur : aucune nuit enregistrée. */
    @Test @Config(qualifiers = "w400dp-h2600dp-mdpi")
    fun newUser() = tour("new", nights = 0)

    /** Réglages. */
    @Test @Config(qualifiers = "w400dp-h3200dp-mdpi")
    fun settings() {
        seed()
        clockAt(600)
        compose.mainClock.autoAdvance = false
        compose.setContent { SomniaTheme { SomniaRoot(app.container) } }
        settle(2000)
        compose.onNodeWithContentDescription("Réglages").performClick()
        shot("tall_8_settings")
    }

    /** Premier lancement : accueil de l'onboarding. */
    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun onboarding() {
        compose.mainClock.autoAdvance = false
        compose.setContent { SomniaTheme { SomniaRoot(app.container) } }
        settle(2000)
        shot("phone_0_onboarding")
    }

    /** Écran de téléphone réaliste : première impression. */
    @Test @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun phone() = tour("phone")

    /** Écran très haut : tout le contenu défilant d'un coup d'œil. */
    @Test @Config(qualifiers = "w400dp-h3200dp-mdpi")
    fun tall() = tour("tall")
}
