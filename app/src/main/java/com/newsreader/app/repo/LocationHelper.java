package com.newsreader.app.repo;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import com.newsreader.app.util.AppExecutors;

import java.util.List;
import java.util.Locale;

/** 通过系统定位 + 逆地理编码获取当前省市，并映射到内置的地方新闻地区。 */
public final class LocationHelper {
    public interface Callback {
        /** province/city 非空表示成功；否则 message 为失败原因。回调在主线程。 */
        void onResult(String province, String city, String message);
    }

    private static final long MAX_LAST_KNOWN_AGE = 10 * 60 * 1000L;
    private static final long LOCATE_TIMEOUT = 9000L;

    private LocationHelper() {
    }

    public static boolean hasPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressWarnings("deprecation")
    public static void locate(final Context context, final Callback cb) {
        final Context app = context.getApplicationContext();
        if (!hasPermission(app)) {
            cb.onResult(null, null, "未授予定位权限");
            return;
        }
        final LocationManager lm = (LocationManager) app.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            cb.onResult(null, null, "系统定位服务不可用");
            return;
        }
        Location best = null;
        try {
            for (String p : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) {
                    best = l;
                }
            }
        } catch (SecurityException ignored) {
        }
        if (best != null && System.currentTimeMillis() - best.getTime() <= MAX_LAST_KNOWN_AGE) {
            resolve(app, best, cb);
            return;
        }

        final Handler main = new Handler(Looper.getMainLooper());
        final boolean[] done = new boolean[]{false};
        final Location[] holder = new Location[]{best};
        final LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                if (done[0]) {
                    return;
                }
                done[0] = true;
                try {
                    lm.removeUpdates(this);
                } catch (Exception ignored) {
                }
                resolve(app, location, cb);
            }

            @Override
            public void onProviderEnabled(String provider) {
            }

            @Override
            public void onProviderDisabled(String provider) {
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {
            }
        };
        main.postDelayed(() -> {
            if (done[0]) {
                return;
            }
            done[0] = true;
            try {
                lm.removeUpdates(listener);
            } catch (Exception ignored) {
            }
            if (holder[0] != null) {
                resolve(app, holder[0], cb);
            } else {
                cb.onResult(null, null, "定位超时，请检查系统定位开关");
            }
        }, LOCATE_TIMEOUT);

        String provider = null;
        try {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                provider = LocationManager.NETWORK_PROVIDER;
            } else if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                provider = LocationManager.GPS_PROVIDER;
            }
        } catch (Exception ignored) {
        }
        if (provider != null) {
            try {
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper());
            } catch (Exception ignored) {
            }
        }
    }

    private static void resolve(final Context app, final Location loc, final Callback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        AppExecutors.io(() -> {
            String province = null;
            String city = null;
            String message = null;
            try {
                if (!Geocoder.isPresent()) {
                    message = "设备不支持地址解析，请手动选择地区";
                } else {
                    Geocoder geocoder = new Geocoder(app, Locale.CHINA);
                    List<Address> list = geocoder.getFromLocation(loc.getLatitude(), loc.getLongitude(), 1);
                    if (list == null || list.isEmpty()) {
                        message = "无法解析所在地区，请手动选择";
                    } else {
                        Address ad = list.get(0);
                        String admin = ad.getAdminArea();
                        String locality = ad.getLocality();
                        if (locality == null || locality.isEmpty()) {
                            locality = ad.getSubAdminArea();
                        }
                        if (locality == null || locality.isEmpty()) {
                            locality = ad.getFeatureName();
                        }
                        province = SettingsStore.normalizeProvince(admin);
                        if (province == null) {
                            message = "当前地区（" + (admin == null ? "未知" : admin) + "）暂不支持地方新闻源";
                        } else {
                            city = SettingsStore.normalizeCity(province, locality);
                        }
                    }
                }
            } catch (Exception e) {
                message = "地址解析失败，请检查网络";
            }
            final String fp = province;
            final String fc = city;
            final String fm = message;
            main.post(() -> {
                if (fp != null) {
                    cb.onResult(fp, fc, null);
                } else {
                    cb.onResult(null, null, fm);
                }
            });
        });
    }
}
