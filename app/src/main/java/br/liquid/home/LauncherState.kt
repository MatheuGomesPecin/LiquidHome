package br.liquid.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Um item da fileira da tela inicial. */
sealed class HomeItem(val id: String, val name: String, val color: Color) {
    class Slot(id: String, name: String, color: Color, val iconRes: Int) : HomeItem(id, name, color)
    class App(val app: AppInfo) : HomeItem(app.pkg, app.label, app.color)
    class AllApps(val count: Int) : HomeItem(ALL_ID, "Todos os apps", Color(0xFF2E7D74))

    companion object {
        const val ALL_ID = "__all__"
    }
}

/** Qual camada está aberta por cima da tela inicial. */
sealed class Overlay {
    object None : Overlay()
    data class Detail(val id: String) : Overlay()
    object Drawer : Overlay()
    data class Picker(val slot: String) : Overlay()
    object Optimizer : Overlay()
}

class LauncherState(private val ctx: Context) {
    private val prefs = Prefs(ctx)

    var apps by mutableStateOf<List<AppInfo>>(emptyList())
        private set
    var inputs by mutableStateOf<List<TvInput>>(emptyList())
        private set
    var favorites by mutableStateOf(prefs.favorites)
        private set
    var slots by mutableStateOf(mapOf("pc" to prefs.slot("pc"), "console" to prefs.slot("console")))
        private set
    var loaded by mutableStateOf(false)
        private set

    var overlay by mutableStateOf<Overlay>(Overlay.None)
    var focusedId by mutableStateOf(SLOT_PC)

    /** Itens na ordem da fileira: PC, Console, apps fixados, "Todos os apps". */
    val homeItems: List<HomeItem>
        get() {
            val byPkg = apps.associateBy { it.pkg }
            val list = mutableListOf<HomeItem>(
                HomeItem.Slot(SLOT_PC, "Meu PC", Color(0xFF2F62B5), R.drawable.ic_pc),
                HomeItem.Slot(SLOT_CONSOLE, "Console", Color(0xFF6B3FBE), R.drawable.ic_console),
            )
            favorites.mapNotNull { byPkg[it] }.forEach { list += HomeItem.App(it) }
            list += HomeItem.AllApps(apps.size)
            return list
        }

    fun item(id: String): HomeItem? = homeItems.firstOrNull { it.id == id }

    suspend fun reload() {
        val (a, i) = withContext(Dispatchers.IO) { Repo.loadApps(ctx) to Repo.loadInputs(ctx) }
        apps = a
        inputs = i
        if (!prefs.hasFavorites) {
            val installed = a.map { it.pkg }.toSet()
            var picks = Prefs.DEFAULT_FAVORITES.filter { it in installed }
            if (picks.isEmpty()) picks = a.take(6).map { it.pkg }
            saveFavorites(picks)
        }
        autoMapSlots()
        loaded = true
        if (item(focusedId) == null) focusedId = SLOT_PC
    }

    suspend fun reloadInputs() {
        inputs = withContext(Dispatchers.IO) { Repo.loadInputs(ctx) }
        autoMapSlots()
    }

    /** Na primeira vez, liga PC ao 1º HDMI e Console ao 2º, se a TV informar as entradas. */
    private fun autoMapSlots() {
        val hdmi = inputs.filter { it.isHdmi }
        if (slots[SLOT_PC] == null && hdmi.isNotEmpty()) setSlot(SLOT_PC, SlotTarget(SlotTarget.INPUT, hdmi[0].id))
        if (slots[SLOT_CONSOLE] == null && hdmi.size > 1) setSlot(SLOT_CONSOLE, SlotTarget(SlotTarget.INPUT, hdmi[1].id))
    }

    fun setSlot(slot: String, target: SlotTarget) {
        prefs.setSlot(slot, target)
        slots = slots + (slot to target)
    }

    /** Texto curto do que um atalho abre, ex.: "HDMI 1". */
    fun slotLabel(slot: String): String {
        val t = slots[slot] ?: return "Não definido"
        return when (t.type) {
            SlotTarget.INPUT -> inputs.firstOrNull { it.id == t.value }?.label ?: "Entrada"
            else -> apps.firstOrNull { it.pkg == t.value }?.label ?: "App"
        }
    }

    fun slotKind(slot: String): String = when (slots[slot]?.type) {
        SlotTarget.INPUT -> "Entrada da TV"
        SlotTarget.APP -> "Aplicativo"
        else -> "—"
    }

    fun activate(item: HomeItem) {
        when (item) {
            is HomeItem.App -> Repo.openApp(ctx, item.app)
            is HomeItem.AllApps -> overlay = Overlay.Drawer
            is HomeItem.Slot -> openSlot(item.id)
        }
    }

    fun openSlot(slot: String) {
        val t = slots[slot]
        if (t == null) {
            Repo.toast(ctx, "Escolha o que este atalho abre")
            overlay = Overlay.Picker(slot)
            return
        }
        when (t.type) {
            SlotTarget.INPUT -> Repo.openInput(ctx, t.value)
            else -> apps.firstOrNull { it.pkg == t.value }?.let { Repo.openApp(ctx, it) }
                ?: Repo.toast(ctx, "O app deste atalho não está mais instalado")
        }
    }

    fun openApp(app: AppInfo) = Repo.openApp(ctx, app)
    fun openSettings() = Repo.openSettings(ctx)
    fun openAppInfo(pkg: String) = Repo.openAppInfo(ctx, pkg)

    fun isPinned(pkg: String) = pkg in favorites

    fun togglePin(pkg: String) {
        if (isPinned(pkg)) {
            saveFavorites(favorites - pkg)
            Repo.toast(ctx, "Removido da tela inicial")
        } else {
            saveFavorites(favorites + pkg)
            Repo.toast(ctx, "Adicionado à tela inicial")
        }
    }

    fun move(pkg: String, delta: Int) {
        val list = favorites.toMutableList()
        val i = list.indexOf(pkg)
        val j = i + delta
        if (i < 0 || j < 0 || j >= list.size) return
        list.removeAt(i)
        list.add(j, pkg)
        saveFavorites(list)
    }

    fun unpin(pkg: String) {
        val items = homeItems
        val idx = items.indexOfFirst { it.id == pkg }
        saveFavorites(favorites - pkg)
        val after = homeItems
        focusedId = after.getOrNull(idx.coerceAtMost(after.size - 1))?.id ?: SLOT_PC
    }

    private fun saveFavorites(list: List<String>) {
        prefs.favorites = list
        favorites = list
    }

    fun close() {
        overlay = Overlay.None
    }

    companion object {
        const val SLOT_PC = "pc"
        const val SLOT_CONSOLE = "console"
    }
}
