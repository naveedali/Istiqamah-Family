package com.istiqamah.family

import android.app.Application
import com.istiqamah.family.di.initKoin
import org.koin.android.ext.koin.androidContext

class IstiqamahFamilyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin {
            androidContext(this@IstiqamahFamilyApp)
        }
    }
}
