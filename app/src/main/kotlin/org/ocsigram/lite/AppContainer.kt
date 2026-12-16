package org.ocsigram.lite

import android.content.Context
import org.ocsigram.lite.tdlib.TdClient

class AppContainer(context: Context) {
    val tdClient = TdClient(context.applicationContext)
}
