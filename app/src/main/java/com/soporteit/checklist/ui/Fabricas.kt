package com.soporteit.checklist.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import com.soporteit.checklist.ChecklistApp
import com.soporteit.checklist.ContenedorApp

/** Acceso al contenedor de dependencias desde los inicializadores de ViewModel. */
val CreationExtras.contenedor: ContenedorApp
    get() = (this[APPLICATION_KEY] as ChecklistApp).contenedor
