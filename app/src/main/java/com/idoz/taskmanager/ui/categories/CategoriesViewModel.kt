package com.idoz.taskmanager.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.CategoryResult
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class CategoriesUiState(
    val categories: List<Category> = emptyList(),
    /** Nombre de tâches actives par catégorie (message de confirmation de suppression). */
    val taskCounts: Map<Long, Int> = emptyMap(),
    val loaded: Boolean = false,
)

/** Ce qu'une modification vient d'enregistrer, pour la barre « Annuler ». */
enum class CategorySaved { NAME, SHAPE }

/** Dernier enregistrement automatique, et les valeurs d'avant, remises par « Annuler ». */
data class CategoryUndo(val id: Long, val what: CategorySaved, val previousName: String, val previousShape: StickerShape)

/** Formulaire de catégorie : création, ou modification de [editingId]. */
data class CategoryForm(
    val name: String = "",
    /** Forme choisie ; null le temps de lire la forme proposée (US-47) ou la catégorie modifiée. */
    val shape: StickerShape? = null,
    val editingId: Long? = null,
    val error: CategoryRules.NameError? = null,
    /** Forme choisie par l'utilisateur, pas seulement proposée. */
    val shapeTouched: Boolean = false,
    val undo: CategoryUndo? = null,
    /** La page peut se fermer ; [created] : la catégorie qui vient d'être créée. */
    val finished: Boolean = false,
    val created: Category? = null,
) {
    /** Création où quelque chose a été saisi : « Retour » demande avant de le perdre. */
    val dirty: Boolean get() = editingId == null && (name.isNotBlank() || shapeTouched)
}

/**
 * Gestion des catégories (US-46, US-51) : liste et formulaire. En modification (1.17.0), chaque
 * changement est enregistré : la forme tout de suite, le nom à la fermeture du clavier, avec
 * « Annuler ». Comme pour une tâche et une absence.
 */
class CategoriesViewModel(private val repository: TaskRepository) : ViewModel() {

    val state: StateFlow<CategoriesUiState> =
        combine(repository.observeCategories(), repository.observeTasks()) { categories, tasks ->
            CategoriesUiState(
                categories = categories,
                taskCounts = tasks.mapNotNull { it.categoryId }.groupingBy { it }.eachCount(),
                loaded = true,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

    /** Catégories existantes, pour refuser un nom en double dès la saisie. */
    private val existing: StateFlow<List<Category>> = repository.observeCategories()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _form = MutableStateFlow(CategoryForm())
    val form: StateFlow<CategoryForm> = _form.asStateFlow()

    /** Vrai pendant un enregistrement ; empêche les doubles appuis. */
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    /** Dernières valeurs enregistrées de la catégorie modifiée ; null en création. */
    private var committed: Category? = null

    /** Couleurs des tâches à l'ouverture de la page : essayer des formes ne les fait pas dériver. */
    private var colors: Map<Long, StickerColor> = emptyMap()
    private val saveLock = Mutex()
    private var undoCounter = 0L

    /** Incrémenté par « Annuler » et à chaque ouverture : un enregistrement demandé avant est abandonné. */
    private var undoneCount = 0

    /** Page « Nouvelle catégorie » : la forme la moins utilisée est proposée (US-47). */
    fun startNew() {
        val asked = open(CategoryForm())
        viewModelScope.launch {
            val shape = CategoryRules.defaultShape(repository.categories().map { it.shape })
            if (asked == undoneCount) _form.update { if (it.shape == null) it.copy(shape = shape) else it }
        }
    }

    /** Page « Modifier la catégorie ». Supprimée entre-temps, la page se ferme. */
    fun startEdit(id: Long) {
        val asked = open(CategoryForm(editingId = id))
        viewModelScope.launch {
            saveLock.withLock {
                val category = repository.categories().firstOrNull { it.id == id }
                val base = repository.categoryColors(id)
                if (asked != undoneCount) return@withLock
                committed = category
                colors = base
                _form.update {
                    if (category == null) it.copy(finished = true) else it.copy(name = category.name, shape = category.shape)
                }
            }
        }
    }

    private fun open(form: CategoryForm): Int {
        committed = null
        colors = emptyMap()
        _saving.value = false
        _form.value = form
        return ++undoneCount
    }

    /** Pendant la saisie : « trop long » et « déjà pris » s'affichent ; « vide » attend l'enregistrement. */
    fun onNameChange(value: String) = _form.update {
        val error = CategoryRules.validateName(value, existing.value, it.editingId).takeIf { e -> e != CategoryRules.NameError.EMPTY }
        it.copy(name = value, error = error)
    }

    fun onShapeChange(shape: StickerShape) {
        _form.update { it.copy(shape = shape, shapeTouched = true) }
        if (committed == null) return
        val asked = undoneCount
        viewModelScope.launch { persist(CategorySaved.SHAPE, asked) }
    }

    /** Modification : le nom est enregistré quand le clavier se ferme ; refusé, l'ancien reste. */
    fun commitName() {
        val base = committed ?: return
        if (CategoryRules.normalizeName(_form.value.name) == base.name) return
        val asked = undoneCount
        viewModelScope.launch { persist(CategorySaved.NAME, asked) }
    }

    private suspend fun persist(what: CategorySaved, asked: Int) = saveLock.withLock {
        if (asked != undoneCount) return@withLock
        val base = committed ?: return@withLock
        val f = _form.value
        val name = if (what == CategorySaved.NAME) f.name else base.name
        val shape = if (what == CategorySaved.SHAPE) f.shape ?: base.shape else base.shape
        if (CategoryRules.normalizeName(name) == base.name && shape == base.shape) return@withLock
        when (val result = repository.updateCategory(base.id, name, shape, colors)) {
            is CategoryResult.Invalid -> _form.update { it.copy(error = result.error) }
            is CategoryResult.Saved -> {
                if (asked != undoneCount) return@withLock
                committed = result.category
                // Plusieurs changements du même réglage à la suite : « Annuler » revient avant le premier.
                _form.update {
                    val kept = it.undo?.takeIf { u -> u.what == what }
                    it.copy(undo = CategoryUndo(++undoCounter, what, kept?.previousName ?: base.name, kept?.previousShape ?: base.shape))
                }
            }
        }
    }

    /** « Annuler » : remet les valeurs d'avant le dernier enregistrement, et les enregistre. */
    fun undo() {
        val notice = _form.value.undo ?: return
        val id = _form.value.editingId ?: return
        val asked = ++undoneCount
        _form.update { it.copy(name = notice.previousName, shape = notice.previousShape, error = null, undo = null) }
        viewModelScope.launch {
            saveLock.withLock {
                val result = repository.updateCategory(id, notice.previousName, notice.previousShape, colors)
                if (result is CategoryResult.Saved && asked == undoneCount) committed = result.category
            }
        }
    }

    /** La barre « Annuler » a fini ses 5 s. */
    fun dismissUndo(id: Long) = _form.update { if (it.undo?.id == id) it.copy(undo = null) else it }

    /** « Retour » en modification : un nom en attente est enregistré, puis la page se ferme. */
    fun leave() {
        if (_saving.value) return
        _saving.value = true
        val asked = undoneCount
        viewModelScope.launch {
            persist(CategorySaved.NAME, asked)
            persist(CategorySaved.SHAPE, asked)
            finish()
        }
    }

    private fun finish(created: Category? = null) {
        _saving.value = false
        _form.update { it.copy(finished = true, created = created, undo = null) }
    }

    /** « Enregistrer » d'une nouvelle catégorie. */
    fun save() {
        val f = _form.value
        val shape = f.shape ?: return
        if (_saving.value || f.finished || f.editingId != null) return
        _saving.value = true
        viewModelScope.launch {
            when (val result = repository.createCategory(f.name, shape)) {
                is CategoryResult.Saved -> finish(result.category)
                is CategoryResult.Invalid -> {
                    _saving.value = false
                    _form.update { it.copy(error = result.error) }
                }
            }
        }
    }

    /** « Supprimer la catégorie », en bas de la modification. */
    fun delete() {
        val id = _form.value.editingId ?: return
        if (_saving.value) return
        _saving.value = true
        undoneCount++
        viewModelScope.launch {
            saveLock.withLock { repository.deleteCategory(id) }
            finish()
        }
    }
}
