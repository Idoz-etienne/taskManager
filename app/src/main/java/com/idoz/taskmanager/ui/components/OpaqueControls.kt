package com.idoz.taskmanager.ui.components

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import com.idoz.taskmanager.ui.theme.palette

/*
 * Champs, boutons et puces au fond plein. Par défaut, Material les laisse transparents : au palier 15
 * de l'éclat, les vagues et la bande se voyaient au travers et semblaient passer devant.
 */

@Composable
internal fun opaqueFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = palette.card,
    unfocusedContainerColor = palette.card,
    disabledContainerColor = palette.card,
    errorContainerColor = palette.card,
)

@Composable
internal fun opaqueOutlinedButtonColors(): ButtonColors =
    ButtonDefaults.outlinedButtonColors(containerColor = palette.card, disabledContainerColor = palette.card)

/** Bouton principal : grisé, il reste plein lui aussi. */
@Composable
internal fun mainButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = palette.button,
    contentColor = palette.onButton,
    disabledContainerColor = palette.chip,
    disabledContentColor = palette.muted,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun opaqueChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(containerColor = palette.card)
