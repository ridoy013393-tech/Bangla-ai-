package com.jarvis.assistant.tools

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Translucent helper activity for requesting runtime permissions cleanly when needed by direct tools.
 */
class PermissionProxyActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val permissions = intent.getStringArrayExtra(EXTRA_PERMISSIONS) ?: emptyArray()
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            finish()
            return
        }
        ActivityCompat.requestPermissions(this, missing.toTypedArray(), REQ_CODE)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        finish()
    }

    companion object {
        private const val EXTRA_PERMISSIONS = "extra_permissions"
        private const val REQ_CODE = 9001

        fun launchIfMissing(context: Context, vararg permissions: String): Boolean {
            val missing = permissions.any {
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
            }
            if (!missing) return false
            val intent = Intent(context, PermissionProxyActivity::class.java).apply {
                putExtra(EXTRA_PERMISSIONS, permissions)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return true
        }
    }
}
