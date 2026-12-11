package com.bootscreen.quotameter.data

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

val Context.quotaMeterDataStore by preferencesDataStore(name = "quota_meter_settings")
