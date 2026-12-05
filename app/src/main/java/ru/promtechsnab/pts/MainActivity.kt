package ru.promtechsnab.pts

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import ru.promtechsnab.pts.ui.AppRoot
import ru.promtechsnab.pts.ui.PtsTheme
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.promtechsnab.pts.vm.AppVm

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
                .launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val vm: AppVm = viewModel()
            PtsTheme(vm.appearance) {
                AppRoot(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val repo = (application as PtsApp).repo
        if (repo.sessionUserId > 0) {
            Thread { repo.touchPresence(repo.sessionUserId) }.start()
        }
    }
}
