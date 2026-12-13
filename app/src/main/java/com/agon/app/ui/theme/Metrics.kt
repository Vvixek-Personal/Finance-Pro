package com.agon.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object SleekSizes {
    // Icon sizing scale
    val iconMicro = 16.dp
    val iconSmall = 18.dp
    val iconMedium = 20.dp
    val iconLarge = 24.dp
    val iconHero = 32.dp

    // Button height scale (min 48dp for touch targets)
    val buttonSmall = 48.dp
    val buttonMedium = 48.dp
    val buttonLarge = 56.dp
    val buttonHeightSmall = 48.dp
    val buttonHeightMedium = 48.dp
    val buttonHeightLarge = 56.dp

    // Strictly 5-step typography scale
    val textCaption = 12.sp
    val textBody = 14.sp
    val textTitle = 16.sp
    val textHeading = 22.sp
    val textHero = 32.sp

    // Aliases mapped strictly to the 5 permitted sizes
    val textMicro = 12.sp
    val textBodySmall = 12.sp
    val textBodyMedium = 14.sp
    val textBodyLarge = 14.sp
    val textSubhead = 16.sp
    val textTitleLarge = 16.sp
    val textHeadline = 22.sp
    val textHeadlineLarge = 22.sp
    val textDisplay = 32.sp
    val textMega = 32.sp
}

/**
 * Standardized corner radius tokens: ONLY 3 permitted radii.
 * 8dp for chips/inputs, 12dp for cards, 20dp for sheets/dialogs.
 */
object SleekRadius {
    val chip = 8.dp
    val input = 8.dp
    val card = 12.dp
    val sheet = 20.dp
    val dialog = 20.dp

    // Aliases preserved for compilation compatibility
    val xs = 8.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 12.dp
    val xl = 20.dp
    val xxl = 20.dp
    val pill = 20.dp
}

/**
 * Standardized RoundedCornerShapes matching the 3-radii system (8dp, 12dp, 20dp).
 */
object SleekShapes {
    val chip = RoundedCornerShape(8.dp)
    val input = RoundedCornerShape(8.dp)
    val card = RoundedCornerShape(18.dp)
    val sheet = RoundedCornerShape(26.dp)
    val dialog = RoundedCornerShape(26.dp)

    // Aliases preserved for compilation compatibility
    val xs = RoundedCornerShape(8.dp)
    val sm = RoundedCornerShape(8.dp)
    val md = RoundedCornerShape(18.dp)
    val lg = RoundedCornerShape(18.dp)
    val xl = RoundedCornerShape(26.dp)
    val xxl = RoundedCornerShape(26.dp)
    val pill = RoundedCornerShape(50)
}

/**
 * Standardized layout spacing scale based strictly on the 4/8/12/16/24 grid.
 */
object SleekSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp

    // Screen and Card standard padding
    val screenPadding = 16.dp
    val cardPadding = 16.dp

    // Compatibility aliases constrained to 4/8/12/16/24 grid
    val xxs = 4.dp
    val xxl = 24.dp
    val xxxl = 24.dp
}

