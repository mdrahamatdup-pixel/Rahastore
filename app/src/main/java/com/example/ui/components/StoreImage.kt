package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R

@DrawableRes
fun resolveProductDrawable(imageKey: String): Int = when (imageKey.lowercase()) {
    "earbuds" -> R.drawable.img_prod_earbuds
    "smartwatch" -> R.drawable.img_prod_smartwatch
    "smartphone" -> R.drawable.img_prod_smartphone
    "headphones" -> R.drawable.img_prod_headphones
    "watch_coral" -> R.drawable.img_prod_watch_coral
    "sneakers" -> R.drawable.img_prod_sneakers
    "runner" -> R.drawable.img_prod_runner
    "bag" -> R.drawable.img_prod_bag
    "sunglasses" -> R.drawable.img_prod_sunglasses
    "serum" -> R.drawable.img_prod_serum
    "kettle" -> R.drawable.img_prod_kettle
    "mug" -> R.drawable.img_prod_mug
    "cat_electronics" -> R.drawable.img_cat_electronics_1798355423491
    "cat_fashion" -> R.drawable.img_cat_fashion_1798355423592
    "cat_home" -> R.drawable.img_cat_home_beauty_1798355422051
    "hero_sale" -> R.drawable.img_hero_mega_sale_1798355420659
    else -> R.drawable.img_prod_earbuds
}

@Composable
fun StoreProductImage(
    imageKey: String,
    imageUrl: String = "",
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val fallbackRes = resolveProductDrawable(imageKey)
    val model: Any = if (imageUrl.startsWith("https://") || imageUrl.startsWith("http://")) {
        imageUrl
    } else {
        fallbackRes
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null

    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = painterResource(fallbackRes),
        modifier = modifier,
        contentScale = contentScale,
    )
}
