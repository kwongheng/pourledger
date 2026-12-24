package com.coffeelog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.coffeelog.data.AppDb
import com.coffeelog.data.newId
import com.coffeelog.ui.BeanListScreen
import com.coffeelog.ui.BeanScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                val nav = rememberNavController()
                val dao = remember { AppDb.get(this).beans() }
                NavHost(nav, startDestination = "beans") {
                    composable("beans") {
                        BeanListScreen(dao, onOpen = { nav.navigate("bean/$it") }, onAdd = { nav.navigate("bean/${newId()}") })
                    }
                    composable("bean/{id}") { entry ->
                        BeanScreen(dao, entry.arguments!!.getString("id")!!, onBack = { nav.popBackStack() })
                    }
                }
            }
        }
    }
}
