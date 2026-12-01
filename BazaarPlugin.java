package com.argavan.faktor;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import ir.cafebazaar.poolakey.Connection;
import ir.cafebazaar.poolakey.Payment;
import ir.cafebazaar.poolakey.config.PaymentConfiguration;
import ir.cafebazaar.poolakey.config.SecurityCheck;
import ir.cafebazaar.poolakey.request.PurchaseRequest;

import kotlin.Unit;

/**
 * پلاگین Capacitor برای پرداخت درون‌برنامه‌ای کافه‌بازار (Poolakey)
 * متدها: available() ، connect({key}) ، restore({sku}) ، purchase({sku, payload})
 * همان قرارداد MyketBilling را دارد تا سمت جاوااسکریپت یکسان کار کند.
 */
@CapacitorPlugin(name = "BazaarBilling")
public class BazaarPlugin extends Plugin {

    private Payment payment;
    private Connection connection;
    private boolean ready = false;
    private boolean busy = false;

    @PluginMethod
    public void available(final PluginCall call) {
        JSObject o = new JSObject();
        o.put("available", StoreUtil.isInstalled(getContext(), "com.farsitel.bazaar"));
        o.put("installer", StoreUtil.installer(getContext()));
        call.resolve(o);
    }

    @PluginMethod
    public void connect(final PluginCall call) {
        final String key = call.getString("key");
        if (key == null || key.trim().isEmpty() || key.startsWith("PASTE")) {
            call.reject("کلید عمومی بازار در برنامه وارد نشده است");
            return;
        }
        if (payment != null && ready) {
            JSObject o = new JSObject();
            o.put("ready", true);
            call.resolve(o);
            return;
        }
        if (busy) { call.reject("یک درخواست دیگر در حال انجام است"); return; }
        busy = true;
        try {
            PaymentConfiguration cfg = new PaymentConfiguration(new SecurityCheck.Enable(key.trim()));
            payment = new Payment(getContext(), cfg);
            connection = payment.connect(cb -> {
                cb.connectionSucceed(() -> {
                    busy = false;
                    ready = true;
                    JSObject o = new JSObject();
                    o.put("ready", true);
                    call.resolve(o);
                    return Unit.INSTANCE;
                });
                cb.connectionFailed(t -> {
                    busy = false;
                    ready = false;
                    call.reject("اتصال به بازار ناموفق بود: " + t.getMessage());
                    return Unit.INSTANCE;
                });
                cb.disconnected(() -> {
                    ready = false;
                    return Unit.INSTANCE;
                });
                return Unit.INSTANCE;
            });
        } catch (Exception e) {
            busy = false;
            call.reject("خطا در اتصال به بازار: " + e.getMessage());
        }
    }

    @PluginMethod
    public void restore(final PluginCall call) {
        final String sku = call.getString("sku");
        if (!ready || payment == null) { call.reject("ابتدا باید به بازار وصل شوید"); return; }
        if (busy) { call.reject("یک درخواست دیگر در حال انجام است"); return; }
        busy = true;
        try {
            payment.getPurchasedProducts(cb -> {
                cb.querySucceed(list -> {
                    busy = false;
                    JSObject o = new JSObject();
                    boolean owned = false;
                    String orderId = "";
                    for (ir.cafebazaar.poolakey.entity.PurchaseInfo p : list) {
                        if (sku != null && sku.equals(p.getProductId())) {
                            owned = true;
                            orderId = p.getOrderId() == null ? "" : p.getOrderId();
                            break;
                        }
                    }
                    o.put("owned", owned);
                    if (owned) o.put("orderId", orderId);
                    call.resolve(o);
                    return Unit.INSTANCE;
                });
                cb.queryFailed(t -> {
                    busy = false;
                    call.reject("بررسی خریدها ناموفق بود: " + t.getMessage());
                    return Unit.INSTANCE;
                });
                return Unit.INSTANCE;
            });
        } catch (Exception e) {
            busy = false;
            call.reject("خطا در بررسی خریدها: " + e.getMessage());
        }
    }

    @PluginMethod
    public void purchase(final PluginCall call) {
        final String sku = call.getString("sku");
        final String payload = call.getString("payload", "");
        if (!ready || payment == null) { call.reject("ابتدا باید به بازار وصل شوید"); return; }
        if (busy) { call.reject("یک درخواست دیگر در حال انجام است"); return; }
        busy = true;
        try {
            payment.purchaseProduct(getActivity().getActivityResultRegistry(),
                    new PurchaseRequest(sku, payload, null), cb -> {
                cb.purchaseSucceed(entity -> {
                    busy = false;
                    JSObject o = new JSObject();
                    o.put("owned", true);
                    o.put("orderId", entity.getOrderId() == null ? "" : entity.getOrderId());
                    call.resolve(o);
                    return Unit.INSTANCE;
                });
                cb.purchaseCanceled(() -> {
                    busy = false;
                    call.reject("خرید لغو شد");
                    return Unit.INSTANCE;
                });
                cb.purchaseFailed(t -> {
                    busy = false;
                    call.reject("خرید انجام نشد: " + t.getMessage());
                    return Unit.INSTANCE;
                });
                cb.failedToBeginFlow(t -> {
                    busy = false;
                    call.reject("شروع خرید ممکن نشد: " + t.getMessage());
                    return Unit.INSTANCE;
                });
                return Unit.INSTANCE;
            });
        } catch (Exception e) {
            busy = false;
            call.reject("خطا در شروع خرید: " + e.getMessage());
        }
    }

    @Override
    protected void handleOnDestroy() {
        try { if (connection != null) connection.disconnect(); } catch (Exception ignored) { }
        connection = null;
        payment = null;
        ready = false;
        busy = false;
        super.handleOnDestroy();
    }
}
