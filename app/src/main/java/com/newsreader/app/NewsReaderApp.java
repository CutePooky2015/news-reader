package com.newsreader.app;

import android.app.Application;

import com.newsreader.app.repo.SettingsStore;

/** 启动时按设置应用日/夜间模式。 */
public class NewsReaderApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        SettingsStore.applyNightMode(SettingsStore.get(this).isNightMode());
    }
}
