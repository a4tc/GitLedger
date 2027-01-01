package com.gitledger.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gitledger.app.data.GitLedgerDatabase
import com.gitledger.app.data.LedgerRepository
import com.gitledger.app.data.SummaryWidgetConfigStore
import com.gitledger.app.ui.GitLedgerApp
import com.gitledger.app.ui.GitLedgerTheme
import com.gitledger.app.ui.LedgerViewModel
import com.gitledger.app.ui.LedgerViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appResolver = applicationContext.contentResolver
        val db = GitLedgerDatabase.get(this)
        val repo = LedgerRepository(db.ledgerDao())
        val widgetConfigStore = SummaryWidgetConfigStore(applicationContext)
        setContent {
            val vm: LedgerViewModel = viewModel(factory = LedgerViewModelFactory(repo, widgetConfigStore))
            val state by vm.state.collectAsStateWithLifecycle()

            val exportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    vm.exportBackup(appResolver, uri)
                }
            }

            val importLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    vm.importBackup(appResolver, uri)
                }
            }

            GitLedgerTheme(darkTheme = state.darkTheme) {
                GitLedgerApp(
                    state = state,
                    vm = vm,
                    onExportBackup = { exportLauncher.launch("gitledger-backup.json") },
                    onImportBackup = { importLauncher.launch(arrayOf("application/json", "text/plain")) }
                )
            }
        }
    }
}
