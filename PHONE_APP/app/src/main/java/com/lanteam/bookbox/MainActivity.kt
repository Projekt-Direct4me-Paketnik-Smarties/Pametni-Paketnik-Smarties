package com.lanteam.bookbox

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.lanteam.bookbox.tsp.LockerRepository
import com.lanteam.bookbox.tsp.submatrix
import com.lanteam.bookbox.ui.theme.MyApplicationTheme
import com.lanteam.bookbox.utils.TSP.algorithms.GA
import com.lanteam.bookbox.utils.TSP.problems.TSP

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                BookBoxApp()
            }
        }
    }
}