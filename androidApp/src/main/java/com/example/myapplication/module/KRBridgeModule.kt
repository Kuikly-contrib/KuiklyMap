package com.example.myapplication.module

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.myapplication.KRApplication
import com.example.myapplication.KuiklyRenderActivity
import com.tencent.kuikly.core.render.android.export.KuiklyRenderBaseModule
import com.tencent.kuikly.core.render.android.export.KuiklyRenderCallback
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date

class KRBridgeModule : KuiklyRenderBaseModule() {

    override fun call(method: String, params: String?, callback: KuiklyRenderCallback?): Any? {
        return when (method) {
            "ssoRequest" -> {
                ssoRequest(params, callback)
            }

            "showAlert" -> {
                showAlert(params, callback)
            }

            "closePage" -> {
                closePage(params)
            }

            "openPage" -> {
                openPage(params)
            }

            "copyToPasteboard" -> {
                copyToPasteboard(params)
            }

            "toast" -> {
                toast(params)
            }

            REQUEST_LOCATION_PERMISSION -> {
                requestLocationPermission(callback)
            }

            "log" -> {
                log(params)
            }

            "reportDT" -> {
                reportDT(params)
            }

            "reportRealtime" -> {
                reportRealtime(params)
            }

            "qqLiveSSORequest" -> {
                qqLiveSSORequest(params, callback)
            }

            "localServeTime" -> {
                localServeTime(params, callback)
            }

            "currentTimestamp" -> {
                currentTimestamp(params)
            }

            "dateFormatter" -> {
                dateFormatter(params)
            }

            else -> callback?.invoke(
                mapOf(
                    "code" to -1,
                    "message" to "方法不存在",
                )
            )
        }
    }

    private fun reportRealtime(params: String?) {
    }

    private fun reportDT(params: String?) {
    }

    private fun log(params: String?) {
        if (params == null) {
            return
        }

        val paramJSON = JSONObject(params)
        Log.i("KuiklyRender", paramJSON.optString("content"))
    }

    private fun toast(params: String?) {
        if (params == null) {
            return
        }
        val paramJSON = JSONObject(params)
        Toast.makeText(
            KRApplication.application,
            paramJSON.optString("content"),
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun requestLocationPermission(callback: KuiklyRenderCallback?) {
        val hostActivity = activity ?: run {
            callback?.invoke(permissionResult(granted = false, message = "当前页面不可用，无法申请定位权限"))
            return
        }
        val deniedPermissions = LOCATION_PERMISSIONS.filter {
            ContextCompat.checkSelfPermission(hostActivity, it) != PackageManager.PERMISSION_GRANTED
        }
        if (deniedPermissions.isEmpty()) {
            callback?.invoke(
                permissionResult(
                    granted = true,
                    message = "定位权限已授权",
                    permissions = LOCATION_PERMISSIONS.toList(),
                )
            )
            return
        }
        pendingLocationPermissionCallback = callback
        ActivityCompat.requestPermissions(
            hostActivity,
            deniedPermissions.toTypedArray(),
            REQUEST_CODE_LOCATION_PERMISSION,
        )
    }

    private fun copyToPasteboard(params: String?) {
        if (params == null) {
            return
        }

        val paramJSON = JSONObject(params)
        (context?.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.also {
            it.setPrimaryClip(ClipData.newPlainText(MODULE_NAME, paramJSON.optString("content")))
        }
    }

    private fun openPage(params: String?) {
        if (params == null) {
            return
        }
        val ctx = context ?: return
        val paramJSON = JSONObject(params)
        val url = paramJSON.optString("url")
    }

    private fun closePage(params: String?) {
        activity?.finish()
    }

    private fun showAlert(params: String?, callback: KuiklyRenderCallback?) {
        if (params == null) {
            return
        }
        val paramJSON = JSONObject(params)
        val titleText = paramJSON.optString("title")
        val message = paramJSON.optString("message")
        val buttons = paramJSON.optJSONArray("buttons") ?: JSONArray()
    }

    private fun ssoRequest(params: String?, callback: KuiklyRenderCallback?) {}

    private fun qqLiveSSORequest(params: String?, callback: KuiklyRenderCallback?) {
    }

    private fun localServeTime(params: String?, callback: KuiklyRenderCallback?) {
        val time = (System.currentTimeMillis() / 1000.0)
        callback?.invoke(
            mapOf(
                "time" to time,
            )
        )
    }

    private fun currentTimestamp(params: String?): String {
        return System.currentTimeMillis().toString()
    }

    private fun dateFormatter(params: String?): String {
        val paramJSONObject = JSONObject(params ?: "{}")
        val data = Date(paramJSONObject.optLong("timeStamp"))
        val format = SimpleDateFormat(paramJSONObject.optString("format"))
        return format.format(data)
    }

    companion object {
        const val MODULE_NAME = "HRBridgeModule"
        private const val REQUEST_LOCATION_PERMISSION = "requestLocationPermission"
        private const val REQUEST_CODE_LOCATION_PERMISSION = 21001
        private val LOCATION_PERMISSIONS = arrayOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )

        private var pendingLocationPermissionCallback: KuiklyRenderCallback? = null

        fun handleLocationPermissionResult(
            activity: KuiklyRenderActivity,
            requestCode: Int,
            permissions: Array<out String>,
            grantResults: IntArray,
        ): Boolean {
            if (requestCode != REQUEST_CODE_LOCATION_PERMISSION) {
                return false
            }
            val callback = pendingLocationPermissionCallback
            pendingLocationPermissionCallback = null
            val deniedPermissions = permissions.filterIndexed { index, _ ->
                grantResults.getOrNull(index) != PackageManager.PERMISSION_GRANTED
            }
            val permanentlyDeniedPermissions = deniedPermissions.filterNot {
                ActivityCompat.shouldShowRequestPermissionRationale(activity, it)
            }
            callback?.invoke(
                permissionResult(
                    granted = deniedPermissions.isEmpty(),
                    message = if (deniedPermissions.isEmpty()) {
                        "定位权限已授权"
                    } else {
                        "请允许定位权限后再试"
                    },
                    permissions = permissions.toList(),
                    deniedPermissions = deniedPermissions,
                    permanentlyDeniedPermissions = permanentlyDeniedPermissions,
                )
            )
            return true
        }

        private fun permissionResult(
            granted: Boolean,
            message: String,
            permissions: List<String> = emptyList(),
            deniedPermissions: List<String> = emptyList(),
            permanentlyDeniedPermissions: List<String> = emptyList(),
        ): Map<String, Any> {
            return linkedMapOf(
                "granted" to granted,
                "message" to message,
                "permissions" to permissions,
                "deniedPermissions" to deniedPermissions,
                "permanentlyDeniedPermissions" to permanentlyDeniedPermissions,
            )
        }
    }
}

private fun JSONObject.toMap(): Map<Any, Any> {
    val map = mutableMapOf<Any, Any>()
    val keys = keys()
    while (keys.hasNext()) {
        val key = keys.next()
        when (val v = opt(key)) {
            is JSONObject -> {
                map[key] = v.toMap()
            }

            else -> {
                v?.also {
                    map[key] = it
                }
            }
        }
    }
    return map
}
