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

    /** متن یکسان خطای خرید برای مایکت و بازار */
    static String purchaseFailMsg(String raw) {
        String r = raw == null ? "" : raw.trim();
        String m = r.toLowerCase();
        if (m.contains("cancel")) return "خرید لغو شد";
        if (m.contains("already") && m.contains("own")) return "این خرید قبلاً انجام شده است؛ گزینهٔ بازیابی خرید را بزنید";
        return r.isEmpty() ? "خرید انجام نشد" : "خرید انجام نشد: " + r;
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
