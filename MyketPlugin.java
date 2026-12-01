package com.argavan.faktor;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import ir.myket.billingclient.IabHelper;
import ir.myket.billingclient.util.Inventory;
import ir.myket.billingclient.util.Purchase;

import java.util.Collections;

/**
 * پلاگین Capacitor برای پرداخت درون‌برنامه‌ای مایکت (Myket Billing Client 2.2)
 * متدها: connect({key}) ، restore({sku}) ، purchase({sku, payload})
 */
@CapacitorPlugin(name = "MyketBilling")
public class MyketPlugin extends Plugin {

    private IabHelper helper;
    private boolean ready = false;
    private boolean busy = false;

    @PluginMethod
    public void connect(final PluginCall call) {
        final String key = call.getString("key");
        if (key == null || key.trim().isEmpty() || key.startsWith("PASTE")) {
            call.reject("کلید عمومی مایکت در برنامه وارد نشده است");
            return;
        }
        if (helper != null && ready) {
            JSObject o = new JSObject();
            o.put("ready", true);
            call.resolve(o);
            return;
        }
        if (busy) {
            call.reject("یک درخواست دیگر در حال انجام است");
            return;
        }
        busy = true;
        try {
            helper = new IabHelper(getContext(), key.trim());
            helper.startSetup(result -> {
                busy = false;
                if (result.isSuccess()) {
                    ready = true;
                    JSObject o = new JSObject();
                    o.put("ready", true);
                    call.resolve(o);
                } else {
                    ready = false;
                    call.reject("اتصال به مایکت ناموفق بود: " + result.getMessage());
                }
            });
        } catch (Throwable e) {
            busy = false;
            call.reject("خطا در اتصال به مایکت: " + e.toString());
        }
    }

    @PluginMethod
    public void restore(final PluginCall call) {
        final String sku = call.getString("sku");
        if (!ready || helper == null) { call.reject("ابتدا باید به مایکت وصل شوید"); return; }
        if (busy) { call.reject("یک درخواست دیگر در حال انجام است"); return; }
        busy = true;
        try {
            helper.queryInventoryAsync(true, Collections.singletonList(sku), (result, inv) -> {
                busy = false;
                if (result.isFailure() || inv == null) {
                    call.reject("بررسی خریدها ناموفق بود: " + result.getMessage());
                    return;
                }
                Purchase p = inv.getPurchase(sku);
                JSObject o = new JSObject();
                o.put("owned", p != null);
                if (p != null) o.put("orderId", p.getOrderId());
                call.resolve(o);
            });
        } catch (Throwable e) {
            busy = false;
            call.reject("خطا در بررسی خریدها: " + e.toString());
        }
    }

    @PluginMethod
    public void purchase(final PluginCall call) {
        final String sku = call.getString("sku");
        final String payload = call.getString("payload", "");
        if (!ready || helper == null) { call.reject("ابتدا باید به مایکت وصل شوید"); return; }
        if (busy) { call.reject("یک درخواست دیگر در حال انجام است"); return; }
        busy = true;
        try {
            helper.launchPurchaseFlow(getActivity(), sku, (result, purchase) -> {
                busy = false;
                if (result.isFailure() || purchase == null) {
                    call.reject(StoreUtil.purchaseFailMsg(result.isFailure() ? result.getMessage() : null));
                    return;
                }
                JSObject o = new JSObject();
                o.put("owned", sku.equals(purchase.getSku()));
                o.put("orderId", purchase.getOrderId());
                call.resolve(o);
            }, payload);
        } catch (Throwable e) {
            busy = false;
            call.reject("خطا در شروع خرید: " + e.toString());
        }
    }

    @PluginMethod
    public void available(final PluginCall call) {
        JSObject o = new JSObject();
        o.put("available", StoreUtil.isInstalled(getContext(), "ir.mservices.market"));
        o.put("installer", StoreUtil.installer(getContext()));
        call.resolve(o);
    }

    @Override
    protected void handleOnDestroy() {
        try { if (helper != null) helper.dispose(); } catch (Throwable ignored) { }
        helper = null;
        ready = false;
        busy = false;
        super.handleOnDestroy();
    }
}
