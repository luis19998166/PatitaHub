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

/** Opciones: foto de perfil, tema y color principal (D-039). */
@Serializable data object Settings

// --- Créditos (Fase 7) ---
/** Historial de créditos de la cuenta propia. */
@Serializable data object CreditHistory

// --- Negocios (Fase 6) ---
/** Crear o editar los datos básicos del negocio propio (nombre, tipo, ubicación). */
@Serializable data object BusinessEdit

/** Personalización Pro del negocio propio. */
@Serializable data object BusinessProEdit

/** Crear (productId null) o editar un producto del stock propio. */
@Serializable data class ProductEdit(val productId: String? = null)

/** Ficha pública de un negocio verificado. */
@Serializable data class BusinessDetail(val businessId: String)

// --- Encuentra mi mascota (Fase 8) ---
/** Publicar una mascota perdida o en adopción. @param kind `PostKind.db` (`perdida` o `adopcion`). */
@Serializable data class PostCreate(val kind: String)

/** Ficha de una publicación (perdida o adopción). */
@Serializable data class PostDetailRoute(val postId: String)

/** Avisar que se vio una mascota perdida. */
@Serializable data class SightingCreate(val postId: String)

// --- Mis mascotas (Fase 9) ---
/** Crear (petId null) o editar una mascota. */
@Serializable data class PetEdit(val petId: String? = null)

/** Ficha de una mascota: datos, recordatorios activos e historial. */
@Serializable data class PetDetailRoute(val petId: String)

/** Crear (reminderId null) o editar un recordatorio de una mascota. */
@Serializable data class ReminderEdit(val petId: String, val reminderId: String? = null)

// --- Pestañas dentro de Home ---
@Serializable data object MapTab
@Serializable data object LostPetsTab
@Serializable data object MyPetsTab
@Serializable data object AccountTab
@Serializable data object MyBusinessTab
@Serializable data object StockTab
