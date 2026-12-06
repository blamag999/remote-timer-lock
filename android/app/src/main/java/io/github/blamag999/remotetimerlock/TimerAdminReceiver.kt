package io.github.blamag999.remotetimerlock

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

class TimerAdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return context.getString(R.string.admin_disable_warning)
    }
}
