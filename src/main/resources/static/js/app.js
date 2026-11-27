/* ============================================================
   Electricity Bill Generator — dashboard logic
- Light/dark theme (persisted)
- Bill form -> POST /api/bills/calculate (server computes the
     authoritative bill; JS never calculates money amounts)
- Receipt rendering, PDF download, print
- Bill history in LocalStorage with search / filter / sort
- Success & error toasts, inline field errors
   All user data is inserted with textContent only (XSS-safe).
   ============================================================ */
(function () {
    'use strict';

    /* ---------- constants & helpers ---------- */
    const STORAGE_KEY = 'ebg.bills.v1';
    const LAST_BILL_KEY = 'ebg.lastBill.v1';
    const THEME_KEY = 'ebg.theme';

    const body = document.body;
    const COMPANY = body.dataset.company || 'Metro Power Supply Co. Ltd.';
    const MAX_UNITS = Number(body.dataset.maxUnits || 100000);

    const inr = new Intl.NumberFormat('en-IN', {
        style: 'currency', currency: 'INR',
        minimumFractionDigits: 2, maximumFractionDigits: 2
    });
    const money = v => inr.format(v);
    const numFmt = new Intl.NumberFormat('en-IN');

    function el(tag, className, text) {
        const node = document.createElement(tag);
        if (className) node.className = className;
        if (text !== undefined && text !== null) node.textContent = text;
        return node;
    }

    const $ = id => document.getElementById(id);

    function formatDate(iso) {
        const d = new Date(iso);
        if (isNaN(d)) return iso;
        return d.toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' });
    }

    function formatMonth(yyyyMM) {
        if (!/^\d{4}-\d{2}$/.test(yyyyMM || '')) return yyyyMM || '—';
        const [y, m] = yyyyMM.split('-').map(Number);
        return new Date(y, m - 1, 1).toLocaleString('en-IN', { month: 'short', year: 'numeric' });
    }

    /* ---------- toasts ---------- */
    function toast(title, message, type) {
        const container = $('toastContainer');
        const t = el('div', 'toast ' + (type || 'info'));
        const textWrap = el('div');
        textWrap.appendChild(el('strong', null, title));
        if (message) textWrap.appendChild(el('small', null, message));
        const close = el('button', 'toast-close', '×');
        close.setAttribute('aria-label', 'Dismiss notification');
        close.addEventListener('click', () => t.remove());
        t.appendChild(textWrap);
        t.appendChild(close);
        if (type === 'error') t.setAttribute('role', 'alert');
        container.appendChild(t);
        setTimeout(() => {
            t.classList.add('leaving');
            setTimeout(() => t.remove(), 300);
        }, 4600);
    }

    /* ---------- theme ---------- */
    (function initTheme() {
        const saved = localStorage.getItem(THEME_KEY);
        const prefersDark = window.matchMedia('(prefers-color-scheme: dark)').matches;
        document.documentElement.dataset.theme = saved || (prefersDark ? 'dark' : 'light');
        $('themeToggle').addEventListener('click', () => {
            const next = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
            document.documentElement.dataset.theme = next;
            localStorage.setItem(THEME_KEY, next);
        });
    })();

    /* ---------- storage ---------- */
    function loadHistory() {
        try {
            const parsed = JSON.parse(localStorage.getItem(STORAGE_KEY) || '[]');
            return Array.isArray(parsed) ? parsed : [];
        } catch (e) {
            return [];
        }
    }

    function saveHistory(list) {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(list));
    }

    /* ---------- form ---------- */
    const form = $('billForm');
    const fields = {
        consumerName: $('consumerName'),
        consumerNumber: $('consumerNumber'),
        billingMonth: $('billingMonth'),
        address: $('address'),
        units: $('units')
    };

    // default billing month = current month
    const now = new Date();
    if (!fields.billingMonth.value) {
        fields.billingMonth.value = now.getFullYear() +
            '-' + String(now.getMonth() + 1).padStart(2, '0');
    }

    function setFieldError(name, message) {
        const input = fields[name];
        const errorEl = form.querySelector('[data-error-for="' + name + '"]');
        if (input) input.classList.toggle('invalid', Boolean(message));
        if (errorEl) errorEl.textContent = message || '';
    }

    function clearFieldErrors() {
        Object.keys(fields).forEach(n => setFieldError(n, ''));
    }

    Object.values(fields).forEach(input =>
        input.addEventListener('input', () => {
            const errEl = form.querySelector('[data-error-for="' + input.name + '"]');
            if (errEl) errEl.textContent = '';
            input.classList.remove('invalid');
        }));

    function clientValidate(payload) {
        let ok = true;
        if (!payload.consumerName || payload.consumerName.trim().length < 2) {
            setFieldError('consumerName', 'Consumer name is required (2-80 characters).');
            ok = false;
        }
        if (!/^[A-Za-z0-9][A-Za-z0-9/-]{2,19}$/.test(payload.consumerNumber || '')) {
            setFieldError('consumerNumber', 'Consumer number must be 3-20 characters (letters, digits, / or -).');
            ok = false;
        }
        const unitsRaw = (payload.unitsRaw || '').trim();
        if (!/^\d{1,6}$/.test(unitsRaw)) {
            setFieldError('units', 'Units must be a whole number — decimals, negatives and text are not allowed.');
            ok = false;
        } else if (Number(unitsRaw) > MAX_UNITS) {
            setFieldError('units', 'Units cannot exceed ' + numFmt.format(MAX_UNITS) + '.');
            ok = false;
        }
        return ok;
    }

    function setBusy(button, busy) {
        const label = button.querySelector('.btn-label');
        const spinner = button.querySelector('.spinner');
        button.disabled = busy;
        if (spinner) spinner.hidden = !busy;
        if (label) label.dataset.original = label.dataset.original || label.textContent;
        if (label) label.textContent = busy ? 'Working…' : label.dataset.original;
    }

    form.addEventListener('submit', async function (event) {
        event.preventDefault();
        clearFieldErrors();

        const payload = {
            consumerName: fields.consumerName.value.trim(),
            consumerNumber: fields.consumerNumber.value.trim(),
            address: fields.address.value.trim(),
            billingMonth: fields.billingMonth.value || undefined,
            units: Number(fields.units.value),
            unitsRaw: fields.units.value
        };
        if (!clientValidate(payload)) return;
        delete payload.unitsRaw;

        const button = $('calculateBtn');
        setBusy(button, true);
        try {
            const response = await fetch('/api/bills/calculate', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            if (!response.ok) {
                await handleApiError(response);
                return;
            }
            const bill = await response.json();
            currentBill = bill;
            localStorage.setItem(LAST_BILL_KEY, JSON.stringify(bill));
            renderReceipt(bill);
            const history = loadHistory();
            history.unshift(bill);
            saveHistory(history);
            renderHistory();
            toast('Bill generated', bill.billNumber + ' · total ' + money(bill.totalAmount), 'success');
        } catch (err) {
            toast('Could not reach the server', 'Check that the Spring Boot application is running.', 'error');
        } finally {
            setBusy(button, false);
        }
    });

    async function handleApiError(response) {
        let data = null;
        try { data = await response.json(); } catch (e) { /* non-JSON error */ }
        if (data && data.fieldErrors) {
            Object.entries(data.fieldErrors).forEach(([field, message]) => setFieldError(field, message));
            toast('Please correct the form', data.message || 'Some fields need attention.', 'error');
        } else {
            toast('Request failed (' + response.status + ')',
                (data && data.message) || 'Unexpected server response.', 'error');
        }
    }

    $('resetBtn').addEventListener('click', () => {
        form.reset();
        clearFieldErrors();
        fields.billingMonth.value = now.getFullYear() + '-' + String(now.getMonth() + 1).padStart(2, '0');
        fields.consumerName.focus();
    });

    /* ---------- receipt rendering ---------- */
    let currentBill = null;

    function metaItem(label, value) {
        const wrap = el('div');
        wrap.appendChild(el('span', 'meta-label', label));
        wrap.appendChild(el('span', 'meta-value', value));
        return wrap;
    }

    function consumerRow(label, value) {
        const row = el('div', 'consumer-row');
        row.appendChild(el('span', 'meta-label', label));
        row.appendChild(el('span', null, value || '—'));
        return row;
    }

    function renderReceipt(bill) {
        const wrap = $('receiptContent');
        wrap.textContent = '';
        const receipt = el('div', 'receipt');

        // header
        const head = el('div', 'receipt-head');
        head.appendChild(el('div', 'receipt-company', COMPANY));
        head.appendChild(el('div', 'receipt-sub', 'Billing Section, Distribution Division · Academic demonstration'));
        head.appendChild(el('div', 'receipt-title', 'ELECTRICITY BILL'));
        receipt.appendChild(head);

        // meta
        const meta = el('div', 'receipt-meta');
        meta.appendChild(metaItem('Bill No.', bill.billNumber));
        meta.appendChild(metaItem('Bill Date', formatDate(bill.generatedAt)));
        meta.appendChild(metaItem('Billing Month', formatMonth(bill.billingMonth)));
        meta.appendChild(metaItem('Consumer No.', bill.consumerNumber));
        receipt.appendChild(meta);

        // consumer
        const consumer = el('div', 'receipt-consumer');
        consumer.appendChild(consumerRow('Consumer Name', bill.consumerName));
        consumer.appendChild(consumerRow('Address', bill.address));
        consumer.appendChild(consumerRow('Units Consumed', numFmt.format(bill.units) + ' kWh'));
        receipt.appendChild(consumer);

        // breakdown table
        const table = el('table', 'receipt-table');
        const thead = el('thead');
        const headRow = el('tr');
        const headMeta = [['Description', null], ['Units', 'mid'], ['Rate', 'mid'], ['Amount', 'num']];
        headMeta.forEach(([h, cls]) => headRow.appendChild(el('th', cls, h)));
        thead.appendChild(headRow);
        table.appendChild(thead);

        const tbody = el('tbody');
        bill.slabs.forEach(slab => {
            const row = el('tr');
            row.appendChild(el('td', null, slab.description));
            row.appendChild(el('td', 'mid', numFmt.format(slab.units)));
            row.appendChild(el('td', 'mid', money(slab.rate) + ' / unit'));
            row.appendChild(el('td', 'num', money(slab.amount)));
            tbody.appendChild(row);
        });
        const energyRow = el('tr', 'subtotal');
        energyRow.appendChild(el('td', null, 'Energy Charge (subtotal)'));
        energyRow.appendChild(el('td', 'mid', ''));
        energyRow.appendChild(el('td', 'mid', ''));
        energyRow.appendChild(el('td', 'num', money(bill.energyCharge)));
        tbody.appendChild(energyRow);
        const fixedRow = el('tr');
        fixedRow.appendChild(el('td', null, 'Fixed Charge (standing charge)'));
        fixedRow.appendChild(el('td', 'mid', '—'));
        fixedRow.appendChild(el('td', 'mid', '—'));
        fixedRow.appendChild(el('td', 'num', money(bill.fixedCharge)));
        tbody.appendChild(fixedRow);
        const totalRow = el('tr', 'total-row');
        const totalLabel = el('td', null, 'TOTAL PAYABLE');
        totalLabel.colSpan = 3;
        totalRow.appendChild(totalLabel);
        totalRow.appendChild(el('td', 'num', money(bill.totalAmount)));
        tbody.appendChild(totalRow);
        table.appendChild(tbody);
        receipt.appendChild(table);

        receipt.appendChild(el('div', 'receipt-words', 'Amount in words: ' + bill.totalInWords));
        receipt.appendChild(el('div', 'receipt-foot',
            'Computer-generated demonstration bill for an academic mini project — not a valid utility invoice.'));

        wrap.appendChild(receipt);
        wrap.classList.remove('hidden');
        $('receiptEmpty').classList.add('hidden');
        $('receiptActions').classList.remove('hidden');
    }

    function clearReceipt() {
        currentBill = null;
        localStorage.removeItem(LAST_BILL_KEY);
        const wrap = $('receiptContent');
        wrap.textContent = '';
        wrap.classList.add('hidden');
        $('receiptEmpty').classList.remove('hidden');
        $('receiptActions').classList.add('hidden');
    }

    /* ---------- PDF / print / copy ---------- */
    $('pdfBtn').addEventListener('click', async function () {
        if (!currentBill) return;
        setBusy(this, true);
        try {
            const payload = {
                consumerName: currentBill.consumerName,
                consumerNumber: currentBill.consumerNumber,
                address: currentBill.address,
                billingMonth: currentBill.billingMonth,
                units: currentBill.units,
                billNumber: currentBill.billNumber,
                generatedAt: currentBill.generatedAt
            };
            const response = await fetch('/api/bills/pdf', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            if (!response.ok) {
                await handleApiError(response);
                return;
            }
            const blob = await response.blob();
            const url = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = 'electricity-bill-' + currentBill.billNumber + '.pdf';
            document.body.appendChild(a);
            a.click();
            a.remove();
            setTimeout(() => URL.revokeObjectURL(url), 4000);
            toast('PDF downloaded', 'electricity-bill-' + currentBill.billNumber + '.pdf', 'success');
        } catch (err) {
            toast('Could not reach the server', 'PDF generation needs the Spring Boot backend.', 'error');
        } finally {
            setBusy(this, false);
        }
    });

    $('printBtn').addEventListener('click', () => {
        if (currentBill) window.print();
    });

    $('copyBtn').addEventListener('click', async function () {
        if (!currentBill) return;
        const text = JSON.stringify(currentBill, null, 2);
        try {
            await navigator.clipboard.writeText(text);
            toast('Copied', 'Bill JSON copied to the clipboard.', 'success');
        } catch (e) {
            toast('Copy failed', 'Your browser blocked clipboard access.', 'error');
        }
    });

    /* ---------- history ---------- */
    const historyTbody = $('historyTbody');
    let historyQuery = '';
    let historyMonthFilter = '';
    let historySort = 'newest';

    function filteredHistory() {
        let list = loadHistory();
        const q = historyQuery.trim().toLowerCase();
        if (q) {
            list = list.filter(b =>
                (b.consumerName || '').toLowerCase().includes(q) ||
                (b.consumerNumber || '').toLowerCase().includes(q) ||
                (b.billNumber || '').toLowerCase().includes(q));
        }
        if (historyMonthFilter) {
            list = list.filter(b => b.billingMonth === historyMonthFilter);
        }
        const by = {
            newest: (a, b) => (b.generatedAt || '').localeCompare(a.generatedAt || ''),
            oldest: (a, b) => (a.generatedAt || '').localeCompare(b.generatedAt || ''),
            amount: (a, b) => (b.totalAmount || 0) - (a.totalAmount || 0),
            units: (a, b) => (b.units || 0) - (a.units || 0)
        }[historySort] || ((a, b) => 0);
        return list.slice().sort(by);
    }

    function actionButton(title, className, html) {
        const b = el('button', 'btn-icon ' + className);
        b.type = 'button';
        b.title = title;
        b.setAttribute('aria-label', title);
        b.innerHTML = html; // static SVG markup only — no user data
        return b;
    }

    const ICONS = {
        view: '<svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M1 12s4-7 11-7 11 7 11 7-4 7-11 7-11-7-11-7z"/><circle cx="12" cy="12" r="3"/></svg>',
        pdf: '<svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M7 10l5 5 5-5M12 15V3"/></svg>',
        del: '<svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 6h18M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2m3 0v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6"/></svg>'
    };

    function renderHistory() {
        const list = filteredHistory();
        historyTbody.textContent = '';

        // month filter options
        const monthSelect = $('historyMonth');
        const months = [...new Set(loadHistory().map(b => b.billingMonth).filter(Boolean))].sort().reverse();
        const previous = monthSelect.value;
        monthSelect.textContent = '';
        monthSelect.appendChild(new Option('All months', ''));
        months.forEach(m => monthSelect.appendChild(new Option(formatMonth(m), m)));
        if (months.includes(previous)) monthSelect.value = previous;

        $('historyCount').textContent = loadHistory().length + (loadHistory().length === 1 ? ' bill' : ' bills');
        $('historyEmpty').classList.toggle('hidden', list.length > 0);
        $('clearHistoryBtn').classList.toggle('hidden', loadHistory().length === 0);

        list.forEach(bill => {
            const row = el('tr');

            const noCell = el('td');
            noCell.appendChild(el('span', 'mono', bill.billNumber));
            row.appendChild(noCell);

            const dateCell = el('td');
            dateCell.appendChild(el('span', null, formatDate(bill.generatedAt)));
            row.appendChild(dateCell);

            const consumerCell = el('td');
            consumerCell.appendChild(el('span', 'cell-main', bill.consumerName));
            consumerCell.appendChild(el('span', 'cell-sub', 'No. ' + bill.consumerNumber));
            row.appendChild(consumerCell);

            row.appendChild(el('td', null, formatMonth(bill.billingMonth)));
            row.appendChild(el('td', 'col-num', numFmt.format(bill.units)));
            row.appendChild(el('td', 'col-num', money(bill.totalAmount)));

            const actions = el('td');
            const wrap = el('div', 'row-actions');

            const view = actionButton('View receipt', '', ICONS.view);
            view.addEventListener('click', () => {
                currentBill = bill;
                renderReceipt(bill);
                $('receipt').scrollIntoView({ behavior: 'smooth', block: 'start' });
            });

            const pdf = actionButton('Download PDF', '', ICONS.pdf);
            pdf.addEventListener('click', async () => {
                currentBill = bill;
                await downloadPdfFor(bill);
            });

            const del = actionButton('Delete bill', 'danger', ICONS.del);
            del.addEventListener('click', () => {
                confirmAction('Delete this bill?',
                    'Remove ' + bill.billNumber + ' from this browser\'s history?',
                    () => {
                        saveHistory(loadHistory().filter(b => b.billNumber !== bill.billNumber));
                        if (currentBill && currentBill.billNumber === bill.billNumber) {
                            clearReceipt();
                        }
                        renderHistory();
                        toast('Bill deleted', bill.billNumber, 'success');
                    });
            });

            wrap.appendChild(view);
            wrap.appendChild(pdf);
            wrap.appendChild(del);
            actions.appendChild(wrap);
            row.appendChild(actions);
            historyTbody.appendChild(row);
        });
        renderStats();
    }

    async function downloadPdfFor(bill) {
        try {
            const payload = {
                consumerName: bill.consumerName,
                consumerNumber: bill.consumerNumber,
                address: bill.address,
                billingMonth: bill.billingMonth,
                units: bill.units,
                billNumber: bill.billNumber,
                generatedAt: bill.generatedAt
            };
            const response = await fetch('/api/bills/pdf', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            if (!response.ok) {
                await handleApiError(response);
                return;
            }
            const blob = await response.blob();
            const url = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = 'electricity-bill-' + bill.billNumber + '.pdf';
            document.body.appendChild(a);
            a.click();
            a.remove();
            setTimeout(() => URL.revokeObjectURL(url), 4000);
            toast('PDF downloaded', 'electricity-bill-' + bill.billNumber + '.pdf', 'success');
        } catch (err) {
            toast('Could not reach the server', 'PDF generation needs the Spring Boot backend.', 'error');
        }
    }

    $('historySearch').addEventListener('input', e => {
        historyQuery = e.target.value;
        renderHistory();
    });
    $('historyMonth').addEventListener('change', e => {
        historyMonthFilter = e.target.value;
        renderHistory();
    });
    $('historySort').addEventListener('change', e => {
        historySort = e.target.value;
        renderHistory();
    });

    /* ---------- confirm modal ---------- */
    let pendingConfirm = null;

    function confirmAction(title, message, action) {
        $('confirmModal').querySelector('h3').textContent = title;
        $('confirmModal').querySelector('p').textContent = message;
        pendingConfirm = action;
        $('confirmModal').classList.remove('hidden');
    }

    function closeModal() {
        $('confirmModal').classList.add('hidden');
        pendingConfirm = null;
    }

    $('confirmCancel').addEventListener('click', closeModal);
    $('confirmModal').addEventListener('click', e => {
        if (e.target === $('confirmModal')) closeModal();
    });
    document.addEventListener('keydown', e => {
        if (e.key === 'Escape' && !$('confirmModal').classList.contains('hidden')) closeModal();
    });
    $('confirmOk').addEventListener('click', () => {
        const action = pendingConfirm;
        closeModal();
        if (action) action();
    });

    $('clearHistoryBtn').addEventListener('click', () => {
        confirmAction('Clear all bill history?',
            'This permanently removes every saved bill from this browser. This cannot be undone.',
            () => {
                saveHistory([]);
                clearReceipt();
                renderHistory();
                toast('History cleared', 'All bills removed from this browser.', 'success');
            });
    });

    /* ---------- stats ---------- */
    function renderStats() {
        const list = loadHistory();
        const bills = list.length;
        const units = list.reduce((sum, b) => sum + (Number(b.units) || 0), 0);
        const amount = list.reduce((sum, b) => sum + (Number(b.totalAmount) || 0), 0);
        $('statBills').textContent = numFmt.format(bills);
        $('statUnits').textContent = numFmt.format(units) + ' kWh';
        $('statAmount').textContent = money(amount);
        $('statAvg').textContent = money(bills ? amount / bills : 0);
    }

    /* ---------- init ---------- */
    localStorage.removeItem(LAST_BILL_KEY);
    renderHistory();
    renderStats();

    // refresh stats whenever history changes elsewhere in the tab
    window.addEventListener('storage', e => {
        if (e.key === STORAGE_KEY) { renderHistory(); renderStats(); }
    });
})();