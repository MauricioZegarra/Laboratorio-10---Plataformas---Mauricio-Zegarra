package com.example.offlinefirstcatalog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.offlinefirstcatalog.di.AppContainer
import com.example.offlinefirstcatalog.sync.SyncScheduler
import com.example.offlinefirstcatalog.ui.ProductScreen
import com.example.offlinefirstcatalog.ui.ProductViewModel
import com.example.offlinefirstcatalog.ui.ProductViewModelFactory
import com.example.offlinefirstcatalog.ui.theme.OfflinefirstcatalogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val repository = AppContainer.getRepository(applicationContext)
        SyncScheduler.triggerImmediateSync(applicationContext)

        setContent {
            OfflinefirstcatalogTheme {
                val viewModel: ProductViewModel = viewModel(
                    factory = ProductViewModelFactory(repository)
                )
                ProductScreen(viewModel)
            }
        }
    }
}