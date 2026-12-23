package com.idoz.taskmanager.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape

/** Couleur neutre qui montre la forme d'une catégorie (une catégorie n'a pas de couleur). */
private val CATEGORY_COLOR = StickerColor.SAND

/** Forme d'une catégorie, dessinée dans une couleur neutre. */
@Composable
fun CategoryShapeView(shape: StickerShape, size: Dp = 20.dp, modifier: Modifier = Modifier) =
    StickerView(Sticker(shape, CATEGORY_COLOR), size = size, modifier = modifier)
