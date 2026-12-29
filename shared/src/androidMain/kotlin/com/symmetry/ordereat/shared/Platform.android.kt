package com.symmetry.ordereat.shared

actual fun platformName(): String = "Android ${android.os.Build.VERSION.RELEASE}"
