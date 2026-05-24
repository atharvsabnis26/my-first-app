package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.data.AppDatabase
import com.example.data.DraftRepository
import com.example.ui.DraftViewModel
import com.example.ui.DraftViewModelFactory
import com.example.ui.HomeScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    // Initialize Room Database, DAO and Repository
    val database = AppDatabase.getDatabase(applicationContext)
    val repository = DraftRepository(database.draftDao())

    // Instantiate DraftViewModel
    val viewModel: DraftViewModel by viewModels {
      DraftViewModelFactory(repository)
    }

    setContent {
      MyApplicationTheme {
        HomeScreen(viewModel = viewModel)
      }
    }
  }
}

