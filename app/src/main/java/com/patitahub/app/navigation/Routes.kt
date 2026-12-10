package com.patitahub.app.navigation

import kotlinx.serialization.Serializable

// Rutas tipadas (Navigation Compose). Detalle y estado de cada una en docs/04_RUTAS.md.

// --- Grafo raíz ---
@Serializable data object Welcome

/** @param accountType `AccountType.dbValue` (`usuario` | `negocio`). */
@Serializable data class Register(val accountType: String)

@Serializable data object Login

/** Contenedor con barra inferior. @param accountType `AccountType.dbValue`. */
@Serializable data class Home(val accountType: String)

@Serializable data object Admin

/** Diagnóstico de subida de fotos (solo builds debug). */
@Serializable data object MediaTest

// --- Pestañas dentro de Home ---
@Serializable data object MapTab
@Serializable data object LostPetsTab
@Serializable data object MyPetsTab
@Serializable data object AccountTab
@Serializable data object MyBusinessTab
@Serializable data object StockTab
