package com.mikonoma.remindmed

import android.content.Context
import android.content.Intent

/** Opens what takes the photos of labels: here the phone's camera app. The `fake` flavor has another. */
@Suppress("UnusedParameter")
fun photoIntent(context: Context, camera: Intent): Intent = camera
