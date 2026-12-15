package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.example.firebase.configureAppCheck
import com.example.navigation.NeetOsAppRoot
import com.example.viewmodel.AppDependencies

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Initialize Firebase App Check BEFORE enableEdgeToEdge/setContent/ViewModels
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val deps = remember { AppDependencies(applicationContext) }
            NeetOsAppRoot(deps = deps)
        }
    }
}
