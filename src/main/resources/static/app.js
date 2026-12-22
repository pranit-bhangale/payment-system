(() => {
    const toastEl = document.getElementById('toast');
    const lastStatusEl = document.getElementById('last-status');
    const paymentJsonEl = document.getElementById('payment-json');
    const paymentDetailEl = document.getElementById('payment-detail');
    const lookupInput = document.getElementById('lookup-payment-id');
    const refundBtn = document.getElementById('refund-btn');
    const idempotencyInput = document.getElementById('idempotency-key');

    let currentPayment = null;

    function showToast(message, type = 'success') {
        toastEl.textContent = message;
        toastEl.className = `toast ${type}`;
        clearTimeout(showToast._timer);
        showToast._timer = setTimeout(() => toastEl.classList.add('hidden'), 4500);
    }

    function setPill(el, text, ok) {
        el.textContent = text;
        el.className = `pill ${ok === true ? 'ok' : ok === false ? 'err' : ''}`;
    }

    function formatMoney(amountMinor, currency = 'INR') {
        const value = Number(amountMinor || 0) / 100;
        try {
            return new Intl.NumberFormat('en-IN', {
                style: 'currency',
                currency: currency.toUpperCase(),
                minimumFractionDigits: 2,
                maximumFractionDigits: 2
            }).format(value);
        } catch {
            return `${value.toFixed(2)} ${currency}`;
        }
    }

    function updateAmountPreview() {
        const preview = document.getElementById('amount-preview');
        const amountEl = document.getElementById('amount-minor-input');
        const currencyEl = document.querySelector('#create-payment-form select[name="currency"]');
        if (!preview || !amountEl || !currencyEl) return;
        const formatted = formatMoney(amountEl.value, currencyEl.value);
        preview.innerHTML = `Displays as <strong>${escapeHtml(formatted)}</strong> on checkout (${Number(amountEl.value || 0)} minor units)`;
    }

    document.getElementById('amount-minor-input')?.addEventListener('input', updateAmountPreview);
    document.querySelector('#create-payment-form select[name="currency"]')?.addEventListener('change', updateAmountPreview);
    updateAmountPreview();

    function renderPaymentDetail(payment) {
        currentPayment = payment;
        if (!payment || !payment.id) {
            paymentDetailEl.className = 'detail-box empty';
            paymentDetailEl.textContent = 'Create or fetch a payment to inspect its state and gateway metadata.';
            refundBtn.disabled = true;
            return;
        }
        lookupInput.value = payment.id;
        refundBtn.disabled = payment.status !== 'CAPTURED';
        paymentDetailEl.className = 'detail-box';
        paymentDetailEl.innerHTML = `
            <div class="kv-grid">
                <span class="kv-key">Payment ID</span><code>${escapeHtml(payment.id)}</code>
                <span class="kv-key">Order ID</span><span>${escapeHtml(payment.merchantOrderId)}</span>
                <span class="kv-key">Gateway</span><strong>${escapeHtml(payment.gatewayType)}</strong>
                <span class="kv-key">Status</span><strong>${escapeHtml(payment.status)}</strong>
                <span class="kv-key">Amount</span><span><strong>${escapeHtml(formatMoney(payment.amountMinor, payment.currency))}</strong> <span class="hint">(${payment.amountMinor} minor)</span></span>
                <span class="kv-key">External Order</span><code>${escapeHtml(payment.externalOrderId || '—')}</code>
                <span class="kv-key">External Payment</span><code>${escapeHtml(payment.externalPaymentId || '—')}</code>
            </div>
        `;
        if (typeof setWebhookTemplate === 'function') {
            if (payment.gatewayType) {
                whGateway.value = payment.gatewayType;
            }
            setWebhookTemplate('captured');
        }
    }

    async function loadRecentPayments() {
        const tbody = document.getElementById('recent-payments-body');
        if (!tbody) return;
        try {
            const res = await fetch('/api/v1/payments');
            if (!res.ok) {
                tbody.innerHTML = '<tr><td colspan="6" class="hint">Unable to load payments</td></tr>';
                return;
            }
            const payments = await res.json();
            if (!payments.length) {
                tbody.innerHTML = '<tr><td colspan="6" class="hint">No payments yet. Create one above!</td></tr>';
                return;
            }
            tbody.innerHTML = '';
            payments.forEach(p => {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td>${escapeHtml(p.merchantOrderId)}</td>
                    <td><strong>${escapeHtml(p.gatewayType)}</strong></td>
                    <td><strong>${escapeHtml(formatMoney(p.amountMinor, p.currency))}</strong></td>
                    <td><span class="pill ${p.status === 'CAPTURED' || p.status === 'REFUNDED' ? 'ok' : (p.status === 'FAILED' ? 'err' : '')}">${escapeHtml(p.status)}</span></td>
                    <td><code>${escapeHtml(p.externalOrderId || '—')}</code></td>
                    <td><button type="button" class="btn secondary sm">Inspect</button></td>
                `;
                tr.querySelector('button').addEventListener('click', () => {
                    renderPaymentDetail(p);
                    paymentJsonEl.textContent = JSON.stringify(p, null, 2);
                    setPill(lastStatusEl, 'LOADED', true);
                });
                tbody.appendChild(tr);
            });
        } catch {
            tbody.innerHTML = '<tr><td colspan="6" class="hint">Backend offline — start Spring Boot on port 8080</td></tr>';
        }
    }

    document.getElementById('refresh-payments')?.addEventListener('click', loadRecentPayments);

    function escapeHtml(value) {
        return String(value ?? '')
            .replaceAll('&', '&amp;')
            .replaceAll('<', '&lt;')
            .replaceAll('>', '&gt;')
            .replaceAll('"', '&quot;')
            .replaceAll("'", '&#39;');
    }

    function generateUuid() {
        return crypto.randomUUID ? crypto.randomUUID() : `idem-${Date.now()}-${Math.random().toString(16).slice(2)}`;
    }

    idempotencyInput.value = generateUuid();
    document.getElementById('gen-idempotency').addEventListener('click', () => {
        idempotencyInput.value = generateUuid();
    });

    // Tabs
    document.querySelectorAll('.tab').forEach(btn => {
        btn.addEventListener('click', () => {
            const target = btn.dataset.tab;
            document.querySelectorAll('.tab').forEach(t => {
                t.classList.toggle('active', t === btn);
                t.setAttribute('aria-selected', String(t === btn));
            });
            document.querySelectorAll('.tab-panel').forEach(p => {
                p.classList.toggle('active', p.id === `tab-${target}`);
            });
            if (target === 'gateways') {
                loadGateways();
            }
        });
    });

    // Create Payment
    document.getElementById('create-payment-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        const body = {
            merchantOrderId: fd.get('merchantOrderId').trim(),
            amountMinor: Number(fd.get('amountMinor')),
            currency: fd.get('currency'),
            country: fd.get('country').trim() || null,
            gateway: fd.get('gateway') || null,
            tenantId: fd.get('tenantId').trim() || null,
            description: fd.get('description').trim() || null
        };
        const headers = {'Content-Type': 'application/json'};
        const idemKey = fd.get('idempotencyKey').trim();
        if (idemKey) {
            headers['Idempotency-Key'] = idemKey;
        }
        try {
            const res = await fetch('/api/v1/payments', {
                method: 'POST',
                headers,
                body: JSON.stringify(body)
            });
            const data = await res.json();
            paymentJsonEl.textContent = JSON.stringify(data, null, 2);
            setPill(lastStatusEl, `HTTP ${res.status}`, res.ok);
            if (!res.ok) {
                showToast(data.message || 'Failed to create payment', 'error');
                return;
            }
            renderPaymentDetail(data);
            loadRecentPayments();
            showToast(`Payment created via ${data.gatewayType} (${data.status})`, 'success');
        } catch (err) {
            setPill(lastStatusEl, 'NETWORK ERROR', false);
            showToast(err.message, 'error');
        }
    });

    // Razorpay Standard Web Checkout
    const rzpCheckoutBtn = document.getElementById('rzp-checkout-btn');
    if (rzpCheckoutBtn) {
        rzpCheckoutBtn.addEventListener('click', async () => {
            const form = document.getElementById('create-payment-form');
            const fd = new FormData(form);
            const amount = Number(fd.get('amountMinor'));
            const currency = fd.get('currency') || 'INR';
            const receipt = (fd.get('merchantOrderId') || '').trim() || `rcpt_${Date.now()}`;
            const description = (fd.get('description') || '').trim() || 'Razorpay Standard Checkout';

            if (!amount || amount < 100) {
                showToast('Minimum amount for Razorpay is 100 paise', 'error');
                return;
            }
            if (typeof window.Razorpay !== 'function') {
                showToast('Razorpay Checkout script failed to load. Check your internet connection.', 'error');
                return;
            }

            rzpCheckoutBtn.disabled = true;
            try {
                const orderRes = await fetch('/api/create-order', {
                    method: 'POST',
                    headers: {'Content-Type': 'application/json'},
                    body: JSON.stringify({amount, currency, receipt})
                });
                const order = await orderRes.json();
                paymentJsonEl.textContent = JSON.stringify(order, null, 2);
                setPill(lastStatusEl, `HTTP ${orderRes.status}`, orderRes.ok);

                if (!orderRes.ok) {
                    showToast(order.message || 'Failed to create Razorpay order', 'error');
                    return;
                }
                loadRecentPayments();
                if (order.internal_payment_id) {
                    const createdRes = await fetch(`/api/v1/payments/${encodeURIComponent(order.internal_payment_id)}`);
                    if (createdRes.ok) {
                        renderPaymentDetail(await createdRes.json());
                    }
                }

                const options = {
                    key: order.key_id,
                    amount: order.amount,
                    currency: order.currency,
                    name: 'Payment System',
                    description: `${description} • ${receipt} (${formatMoney(order.amount, order.currency)})`,
                    order_id: order.order_id,
                    notes: {
                        merchant_order_id: receipt
                    },
                    handler: async (response) => {
                        try {
                            const verifyRes = await fetch('/api/verify-payment', {
                                method: 'POST',
                                headers: {'Content-Type': 'application/json'},
                                body: JSON.stringify({
                                    razorpay_order_id: response.razorpay_order_id,
                                    razorpay_payment_id: response.razorpay_payment_id,
                                    razorpay_signature: response.razorpay_signature
                                })
                            });
                            const verifyData = await verifyRes.json();
                            paymentJsonEl.textContent = JSON.stringify(verifyData, null, 2);
                            setPill(lastStatusEl, `HTTP ${verifyRes.status}`, verifyRes.ok);
                            if (verifyRes.ok && verifyData.verified) {
                                showToast(`Payment verified! ID: ${verifyData.payment_id}`, 'success');
                                if (verifyData.internal_payment_id) {
                                    const refreshed = await fetch(`/api/v1/payments/${encodeURIComponent(verifyData.internal_payment_id)}`);
                                    if (refreshed.ok) {
                                        renderPaymentDetail(await refreshed.json());
                                    }
                                }
                                loadRecentPayments();
                            } else {
                                showToast(verifyData.message || 'Signature verification failed', 'error');
                            }
                        } catch (err) {
                            setPill(lastStatusEl, 'VERIFY ERROR', false);
                            showToast(`Verification request failed: ${err.message}`, 'error');
                        }
                    },
                    modal: {
                        ondismiss: () => {
                            showToast('Payment cancelled by user', 'error');
                        }
                    }
                };

                const rzp = new window.Razorpay(options);
                rzp.on('payment.failed', (failure) => {
                    const desc = failure?.error?.description || 'Payment failed';
                    paymentJsonEl.textContent = JSON.stringify(failure, null, 2);
                    setPill(lastStatusEl, 'PAYMENT FAILED', false);
                    showToast(desc, 'error');
                });
                rzp.open();
            } catch (err) {
                setPill(lastStatusEl, 'NETWORK ERROR', false);
                showToast(err.message, 'error');
            } finally {
                rzpCheckoutBtn.disabled = false;
            }
        });
    }

    // Lookup Payment
    document.getElementById('lookup-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const id = lookupInput.value.trim();
        if (!id) return;
        try {
            const res = await fetch(`/api/v1/payments/${encodeURIComponent(id)}`);
            const data = await res.json();
            paymentJsonEl.textContent = JSON.stringify(data, null, 2);
            setPill(lastStatusEl, `HTTP ${res.status}`, res.ok);
            if (!res.ok) {
                showToast(data.message || 'Payment not found', 'error');
                return;
            }
            renderPaymentDetail(data);
            showToast(`Loaded payment ${data.id}`, 'success');
        } catch (err) {
            setPill(lastStatusEl, 'NETWORK ERROR', false);
            showToast(err.message, 'error');
        }
    });

    // Refund Payment
    document.getElementById('refund-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentPayment) return;
        const fd = new FormData(e.target);
        const amountRaw = fd.get('amountMinor');
        const body = {
            amountMinor: amountRaw ? Number(amountRaw) : null,
            reason: fd.get('reason').trim() || null
        };
        try {
            const res = await fetch(`/api/v1/payments/${encodeURIComponent(currentPayment.id)}/refunds`, {
                method: 'POST',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify(body)
            });
            const data = await res.json();
            paymentJsonEl.textContent = JSON.stringify(data, null, 2);
            setPill(lastStatusEl, `HTTP ${res.status}`, res.ok);
            if (!res.ok) {
                showToast(data.message || 'Refund failed', 'error');
                return;
            }
            showToast(`Refund initiated (${data.status})`, 'success');
            const refreshed = await fetch(`/api/v1/payments/${encodeURIComponent(currentPayment.id)}`);
            if (refreshed.ok) {
                renderPaymentDetail(await refreshed.json());
            }
            loadRecentPayments();
        } catch (err) {
            setPill(lastStatusEl, 'NETWORK ERROR', false);
            showToast(err.message, 'error');
        }
    });

    // Runtime Gateways
    async function loadGateways() {
        const container = document.getElementById('gateways-list');
        container.innerHTML = '<p class="hint">Loading gateways...</p>';
        try {
            const res = await fetch('/api/v1/admin/gateways');
            const gateways = await res.json();
            if (!res.ok) {
                container.innerHTML = `<p class="hint">${escapeHtml(gateways.message || 'Failed to load gateways')}</p>`;
                return;
            }
            container.innerHTML = '';
            gateways.forEach(gw => {
                const card = document.createElement('form');
                card.className = 'gateway-card';
                card.innerHTML = `
                    <div class="gateway-card-head">
                        <strong>${escapeHtml(gw.gatewayType)}</strong>
                        <span class="badge ${gw.enabled ? 'on' : 'off'}">${gw.enabled ? 'ENABLED' : 'DISABLED'}</span>
                    </div>
                    <label class="toggle-row">
                        <input type="checkbox" name="enabled" ${gw.enabled ? 'checked' : ''}>
                        Enabled at runtime
                    </label>
                    <label>
                        Priority (lower = preferred)
                        <input type="number" name="priority" min="0" value="${gw.priority}">
                    </label>
                    <label>
                        Supported Currencies (comma-separated)
                        <input type="text" name="supportedCurrencies" value="${escapeHtml(gw.supportedCurrencies)}">
                    </label>
                    <div class="actions">
                        <button type="submit" class="btn primary">Save ${escapeHtml(gw.gatewayType)}</button>
                    </div>
                `;
                card.addEventListener('submit', async (e) => {
                    e.preventDefault();
                    const payload = {
                        enabled: card.elements.enabled.checked,
                        priority: Number(card.elements.priority.value),
                        supportedCurrencies: card.elements.supportedCurrencies.value.trim()
                    };
                    const updateRes = await fetch(`/api/v1/admin/gateways/${encodeURIComponent(gw.gatewayType)}`, {
                        method: 'PATCH',
                        headers: {'Content-Type': 'application/json'},
                        body: JSON.stringify(payload)
                    });
                    if (!updateRes.ok) {
                        const err = await updateRes.json();
                        showToast(err.message || 'Update failed', 'error');
                        return;
                    }
                    showToast(`${gw.gatewayType} updated at runtime`, 'success');
                    loadGateways();
                });
                container.appendChild(card);
            });
        } catch (err) {
            container.innerHTML = `<p class="hint">${escapeHtml(err.message)}</p>`;
        }
    }

    document.getElementById('refresh-gateways').addEventListener('click', loadGateways);

    // Webhook Tester
    const whGateway = document.getElementById('wh-gateway');
    const whPayload = document.getElementById('wh-payload');
    const whSecret = document.getElementById('wh-secret');
    const whStatus = document.getElementById('wh-status');
    const whResponse = document.getElementById('wh-response');
    const whSigHeader = document.getElementById('wh-sig-header');
    const whSigValue = document.getElementById('wh-sig-value');

    function setWebhookTemplate(kind = 'captured') {
        const gw = whGateway.value;
        const nowSec = Math.floor(Date.now() / 1000);
        const extOrder = currentPayment?.externalOrderId || 'order_demo_123';
        const extPay = currentPayment?.externalPaymentId || 'pay_demo_123';

        if (gw === 'RAZORPAY') {
            whPayload.value = JSON.stringify({
                event: kind === 'failed' ? 'payment.failed' : 'payment.captured',
                created_at: nowSec,
                payload: {
                    payment: {
                        entity: {
                            id: extPay,
                            order_id: extOrder,
                            amount: currentPayment?.amountMinor || 50000,
                            currency: currentPayment?.currency || 'INR',
                            error_code: kind === 'failed' ? 'BAD_REQUEST_ERROR' : null,
                            error_description: kind === 'failed' ? 'Simulated failure' : null
                        }
                    }
                }
            }, null, 2);
        } else {
            whPayload.value = JSON.stringify({
                id: `evt_${nowSec}`,
                type: kind === 'failed' ? 'payment_intent.payment_failed' : 'payment_intent.succeeded',
                created: nowSec,
                data: {
                    object: {
                        id: extPay.startsWith('pi_') ? extPay : 'pi_demo_123',
                        object: 'payment_intent',
                        amount: currentPayment?.amountMinor || 2500,
                        currency: (currentPayment?.currency || 'USD').toLowerCase(),
                        last_payment_error: kind === 'failed'
                            ? {code: 'card_declined', message: 'Simulated decline'}
                            : null
                    }
                }
            }, null, 2);
        }
    }

    whGateway.addEventListener('change', () => setWebhookTemplate('captured'));
    document.querySelectorAll('[data-template]').forEach(btn => {
        btn.addEventListener('click', () => setWebhookTemplate(btn.dataset.template));
    });
    setWebhookTemplate('captured');
    loadRecentPayments();

    async function hmacSha256Hex(message, secret) {
        const enc = new TextEncoder();
        const key = await crypto.subtle.importKey(
            'raw',
            enc.encode(secret),
            {name: 'HMAC', hash: 'SHA-256'},
            false,
            ['sign']
        );
        const sig = await crypto.subtle.sign('HMAC', key, enc.encode(message));
        return Array.from(new Uint8Array(sig))
            .map(b => b.toString(16).padStart(2, '0'))
            .join('');
    }

    document.getElementById('webhook-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const gw = whGateway.value;
        const secret = whSecret.value;
        const rawBody = whPayload.value;
        const headers = {'Content-Type': 'application/json'};
        try {
            if (gw === 'RAZORPAY') {
                const sig = await hmacSha256Hex(rawBody, secret);
                headers['X-Razorpay-Signature'] = sig;
                headers['X-Razorpay-Event-Id'] = `evt_ui_${Date.now()}`;
                whSigHeader.textContent = 'X-Razorpay-Signature';
                whSigValue.textContent = sig;
            } else {
                const ts = Math.floor(Date.now() / 1000);
                const sig = await hmacSha256Hex(`${ts}.${rawBody}`, secret);
                const headerVal = `t=${ts},v1=${sig}`;
                headers['Stripe-Signature'] = headerVal;
                whSigHeader.textContent = 'Stripe-Signature';
                whSigValue.textContent = headerVal;
            }
            const res = await fetch(`/api/v1/webhooks/${gw}`, {
                method: 'POST',
                headers,
                body: rawBody
            });
            const data = await res.json();
            whResponse.textContent = JSON.stringify(data, null, 2);
            setPill(whStatus, `HTTP ${res.status}`, res.ok);
            showToast(res.ok ? `Webhook ${data.status}` : (data.message || 'Webhook rejected'), res.ok ? 'success' : 'error');
            if (res.ok) {
                loadRecentPayments();
                if (currentPayment?.id) {
                    const refreshed = await fetch(`/api/v1/payments/${encodeURIComponent(currentPayment.id)}`);
                    if (refreshed.ok) {
                        renderPaymentDetail(await refreshed.json());
                    }
                }
            }
        } catch (err) {
            setPill(whStatus, 'ERROR', false);
            showToast(err.message, 'error');
        }
    });
})();
