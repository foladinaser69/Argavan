package com.argavan.faktor;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

/** ابزار مشترک: نصب‌بودن اپ فروشگاه و تشخیص فروشگاهی که برنامه از آن نصب شده */
final class StoreUtil {
    private StoreUtil() { }

    static boolean isInstalled(Context c, String pkg) {
        try { c.getPackageManager().getPackageInfo(pkg, 0); return true; }
        catch (Exception e) { return false; }
    }

    static String installer(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            String me = c.getPackageName();
            String s = Build.VERSION.SDK_INT >= 30
                    ? pm.getInstallSourceInfo(me).getInstallingPackageName()
                    : pm.getInstallerPackageName(me);
            return s == null ? "" : s;
        } catch (Exception e) { return ""; }
    }
}
