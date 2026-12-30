package com.nil.behisebe

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nil.behisebe.ui.navigation.AppNavigation
import com.nil.behisebe.ui.theme.BehisebeTheme

class MainActivity : ComponentActivity() {
    internal var addExpenseRequested by mutableStateOf(false)
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // With saved state this is a rotation or a return, and the request was handled before.
        if (savedInstanceState == null) addExpenseRequested = intent.isAddExpenseRequest()
        enableEdgeToEdge()
        setContent {
            BehisebeTheme {
                AppNavigation(
                    addExpenseRequested = addExpenseRequested,
                    onAddExpenseHandled = { addExpenseRequested = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.isAddExpenseRequest()) addExpenseRequested = true
    }
}
