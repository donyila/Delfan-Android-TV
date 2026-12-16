package com.delfan.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import com.delfan.tv.ui.DelfanApp
import com.delfan.tv.ui.theme.DelfanTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // The whole app is Persian and must always lay out right-to-left,
            // even if the TV system language is not Persian.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                DelfanTheme { DelfanApp() }
            }
        }
    }
}
