package com.symmetry.ordereat.shared

import platform.UIKit.UIDevice

actual fun platformName(): String = UIDevice.currentDevice.run { "$systemName $systemVersion" }
