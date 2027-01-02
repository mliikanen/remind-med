package com.mikonoma.remindmed.ui

import androidx.compose.runtime.Composable
import com.mikonoma.remindmed.AppGraph
import com.mikonoma.remindmed.history.HistoryProcessor
import com.mikonoma.remindmed.history.HistoryState
import com.mikonoma.remindmed.meds.MedFormProcessor
import com.mikonoma.remindmed.meds.MedFormState
import com.mikonoma.remindmed.meds.MedsProcessor
import com.mikonoma.remindmed.meds.MedsState
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.local
import com.mikonoma.remindmed.settings.ModelsProcessor
import com.mikonoma.remindmed.settings.SettingsProcessor
import com.mikonoma.remindmed.today.TodayProcessor
import org.fuusio.kide.navigation.ScreenContext
import org.fuusio.kide.navigation.ScreenNavKey
import org.fuusio.kide.navigation.ScreenNavKeyRegistry
import org.fuusio.kide.navigation.currentNavKey

// Kide finds a screen's processor by its key, and after a rotation the keys are new objects. So a key is equal to another by what it
// opens (data classes, or by class), never by the graph, or the rotated screen would start over.

/**
 * Lets the screen of this key navigate only while it is on top. It can still be tapped while it moves out, and a second tap would close
 * the screen below it, or open the next one twice.
 */
fun ScreenNavKey<*>.ifOnTop(context: ScreenContext<*>, navigate: ScreenContext<*>.() -> Unit) {
    if (context.backStack.currentNavKey() == this) context.navigate()
}

/** Today is always below the other main screens, so that going back leads there. */
private fun ScreenContext<*>.switchTo(screen: MainScreen, graph: AppGraph) {
    val key = when (screen) {
        MainScreen.TODAY -> return onBack()
        MainScreen.MEDS -> MedsNavKey(graph)
        MainScreen.HISTORY -> HistoryNavKey(graph)
    }
    if (backStack.currentNavKey() !is TodayNavKey) backStack.removeAt(backStack.lastIndex)
    navigateTo(key)
}

/** Must run before the first screen shows, which may be one that Android restores. */
fun registerScreens(graph: AppGraph) = listOf(
    TodayNavKey(graph),
    MedsNavKey(graph),
    HistoryNavKey(graph),
    MedFormNavKey(graph, null),
    SettingsNavKey(graph),
    ModelsNavKey(graph),
).forEach(ScreenNavKeyRegistry::register)

class TodayNavKey(private val graph: AppGraph) : ScreenNavKey<TodayProcessor> {
    override val serialKey = "today"

    override fun createProcessor() = TodayProcessor(graph.reminders, graph.phone, graph.accountsOnScreen)

    override val screen: @Composable (ScreenContext<TodayProcessor>) -> Unit = { context ->
        TodayScreen(
            context.processor,
            onAddMed = { ifOnTop(context) { navigateTo(MedFormNavKey(graph, null)) } },
            onShowAccount = { ifOnTop(context) { navigateTo(SettingsNavKey(graph)) } },
            navigationBar = { MainBar(MainScreen.TODAY) { ifOnTop(context) { switchTo(it, graph) } } },
        )
    }

    override fun equals(other: Any?) = other is TodayNavKey

    override fun hashCode() = serialKey.hashCode()

    override fun toString() = "TodayNavKey"
}

class MedsNavKey(private val graph: AppGraph) : ScreenNavKey<MedsProcessor> {
    override val serialKey = "meds"

    override val stateSerializer get() = MedsState.serializer()

    override fun createProcessor() = MedsProcessor(graph.reminders, graph.accountsOnScreen)

    override val screen: @Composable (ScreenContext<MedsProcessor>) -> Unit = { context ->
        MedsScreen(
            context.processor,
            onShowForm = { med -> ifOnTop(context) { navigateTo(MedFormNavKey(graph, med)) } },
            onShowSettings = { ifOnTop(context) { navigateTo(SettingsNavKey(graph)) } },
            navigationBar = { MainBar(MainScreen.MEDS) { ifOnTop(context) { switchTo(it, graph) } } },
        )
    }

    override fun equals(other: Any?) = other is MedsNavKey

    override fun hashCode() = serialKey.hashCode()

    override fun toString() = "MedsNavKey"
}

class HistoryNavKey(private val graph: AppGraph) : ScreenNavKey<HistoryProcessor> {
    override val serialKey = "history"

    override val stateSerializer get() = HistoryState.serializer()

    override fun createProcessor() = HistoryProcessor(graph.history, graph.accountsOnScreen)

    override val screen: @Composable (ScreenContext<HistoryProcessor>) -> Unit = { context ->
        HistoryScreen(
            context.processor,
            onShowSettings = { ifOnTop(context) { navigateTo(SettingsNavKey(graph)) } },
            navigationBar = { MainBar(MainScreen.HISTORY) { ifOnTop(context) { switchTo(it, graph) } } },
        )
    }

    override fun equals(other: Any?) = other is HistoryNavKey

    override fun hashCode() = serialKey.hashCode()

    override fun toString() = "HistoryNavKey"
}

/** The form of [med], or of a new one if it is null. */
class MedFormNavKey(private val graph: AppGraph, private val med: MedId?) : ScreenNavKey<MedFormProcessor> {
    override val serialKey = "med-form"

    override val stateSerializer get() = MedFormState.serializer()

    override fun createProcessor() = MedFormProcessor(med, graph.reminders, graph.notes, graph.engineSettings, graph.connecting, graph.labels)

    override val screen: @Composable (ScreenContext<MedFormProcessor>) -> Unit = { context ->
        MedFormScreen(
            context.processor,
            isNew = med == null,
            onClose = { ifOnTop(context) { onBack() } },
            onShowSettings = { ifOnTop(context) { navigateTo(SettingsNavKey(graph)) } },
            onShowModels = { ifOnTop(context) { navigateTo(ModelsNavKey(graph)) } },
        )
    }

    override fun saveArgs() = med?.value

    override fun restoreArgs(args: String) = MedFormNavKey(graph, MedId(args))

    override fun equals(other: Any?) = other is MedFormNavKey && other.med == med

    override fun hashCode() = med.hashCode()

    override fun toString() = "MedFormNavKey($med)"
}

class SettingsNavKey(private val graph: AppGraph) : ScreenNavKey<SettingsProcessor> {
    override val serialKey = "settings"

    override fun createProcessor() = SettingsProcessor(graph.engineSettings, graph.connecting, graph.labels, graph.accountsOnScreen, graph.phoneReading)

    override val screen: @Composable (ScreenContext<SettingsProcessor>) -> Unit = { context ->
        SettingsScreen(
            context.processor,
            onClose = { ifOnTop(context) { onBack() } },
            onShowModels = { ifOnTop(context) { navigateTo(ModelsNavKey(graph)) } },
            onSignIn = { activity -> graph.accountsOnScreen.signIn(activity) },
        )
    }

    override fun equals(other: Any?) = other is SettingsNavKey

    override fun hashCode() = serialKey.hashCode()

    override fun toString() = "SettingsNavKey"
}

class ModelsNavKey(private val graph: AppGraph) : ScreenNavKey<ModelsProcessor> {
    override val serialKey = "models"

    override fun createProcessor() = ModelsProcessor(graph.engineSettings, graph.parser, graph.phoneReading) { graph.now().local(graph.zone()).toLocalDate() }

    override val screen: @Composable (ScreenContext<ModelsProcessor>) -> Unit = { context ->
        ModelsScreen(context.processor, onClose = { ifOnTop(context) { onBack() } })
    }

    override fun equals(other: Any?) = other is ModelsNavKey

    override fun hashCode() = serialKey.hashCode()

    override fun toString() = "ModelsNavKey"
}
