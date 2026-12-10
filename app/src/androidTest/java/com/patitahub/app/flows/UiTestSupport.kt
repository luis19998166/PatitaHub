package com.patitahub.app.flows

import androidx.annotation.StringRes
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.test.platform.app.InstrumentationRegistry

/** Texto de la app (los tests leen los mismos strings que la UI). */
fun str(@StringRes id: Int, vararg args: Any): String =
    InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)

/** Campo de texto por su etiqueta. */
fun ComposeContentTestRule.field(label: String): SemanticsNodeInteraction =
    onNode(hasSetTextAction() and hasText(label))

/** Botón (o elemento clickeable) por su texto. */
fun ComposeContentTestRule.button(text: String): SemanticsNodeInteraction =
    onNode(hasClickAction() and hasText(text))

/** El primer nodo con ese texto (los errores pueden repetirse en varios campos). */
fun ComposeContentTestRule.onNodeWithTextOnce(text: String): SemanticsNodeInteraction =
    onAllNodes(hasText(text))[0]
