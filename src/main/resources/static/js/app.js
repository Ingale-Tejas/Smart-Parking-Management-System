/* =====================================================================
   SMART PARKING MANAGEMENT SYSTEM - FRONTEND LOGIC
   All data is fetched live from Spring Boot + MySQL (no hardcoded data).
   ===================================================================== */

let activePricingRules = null;
let currentScreenId = "screen-main";
let selectedReservationSlot = "";

document.addEventListener("DOMContentLoaded", () => {
    setDefaultDateAndTimeInputs();
    refreshAll();
    updateCustomerServiceButtons();

    // Auto-refresh Admin Dashboard table every 5 seconds when active
    setInterval(() => {
        if (currentScreenId === "screen-admin-bookings") {
            loadAdminDashboard();
            loadAdminBookings();
        }
        if (currentScreenId === "screen-customer-reservation") {
            refreshReservableSlotBlocksOnly();
        }
    }, 5000);
});

function setDefaultDateAndTimeInputs() {
    const now = new Date();
    const yyyy = now.getFullYear();
    const mm = String(now.getMonth() + 1).padStart(2, "0");
    const dd = String(now.getDate()).padStart(2, "0");
    document.getElementById("report-date-input").value = `${yyyy}-${mm}-${dd}`;
    populateReservationTimeDropdown();
}

/**
 * Option 1: Clean 30-minute interval dropdown (08:00, 08:30, 09:00 ... 21:00)
 * plus "Now (Immediate)" when within operating hours so testing works anytime.
 */
function populateReservationTimeDropdown() {
    const select = document.getElementById("adv-time");
    if (!select) return;

    const cfg = activePricingRules || { openingHour: 8, closingHour: 22 };
    const openMin = cfg.openingHour * 60;
    const lastStartMin = (cfg.closingHour - 1) * 60;

    const now = new Date();
    const nowMin = now.getHours() * 60 + now.getMinutes();
    const prevValue = select.value;

    const options = [];
    if (nowMin >= openMin && nowMin <= lastStartMin) {
        const nowStr = `${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;
        options.push({ value: "NOW", label: `Now (Immediate — ${nowStr})` });
    }

    for (let m = openMin; m <= lastStartMin; m += 30) {
        if (m >= nowMin) {
            const hh = String(Math.floor(m / 60)).padStart(2, "0");
            const min = String(m % 60).padStart(2, "0");
            const val = `${hh}:${min}`;
            options.push({ value: val, label: formatTimeDisplay12h(Math.floor(m / 60), m % 60, val) });
        }
    }

    if (options.length === 0) {
        options.push({ value: "", label: "No slots remaining today (Closed)" });
    }

    select.innerHTML = options.map(o => `<option value="${o.value}">${o.label}</option>`).join("");
    if (prevValue && options.some(o => o.value === prevValue)) {
        select.value = prevValue;
    }
}

function formatTimeDisplay12h(hour24, min, val24) {
    const suffix = hour24 >= 12 ? "PM" : "AM";
    const hour12 = hour24 % 12 === 0 ? 12 : hour24 % 12;
    return `${val24} (${String(hour12).padStart(2, "0")}:${String(min).padStart(2, "0")} ${suffix})`;
}

function getResolvedArrivalTime() {
    const val = document.getElementById("adv-time").value;
    if (!val) return "";
    if (val === "NOW") {
        const now = new Date();
        return `${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;
    }
    return val;
}

function navigateTo(screenId) {
    currentScreenId = screenId;
    document.querySelectorAll(".screen").forEach(el => el.classList.add("hidden"));
    document.getElementById(screenId).classList.remove("hidden");
    window.scrollTo({ top: 0, behavior: "smooth" });
}

async function refreshAll() {
    await loadPricingRules();
    await loadWalkInEstimate();
    await refreshAdvancePreview();
    await loadAdminDashboard();
    await loadAdminBookings();
}

// =====================================================================
// API Helper
// =====================================================================
async function apiFetch(url, options = {}) {
    const response = await fetch(url, {
        headers: { "Content-Type": "application/json" },
        ...options
    });
    const text = await response.text();
    let data = null;
    try {
        data = text ? JSON.parse(text) : null;
    } catch {
        data = text;
    }

    if (!response.ok) {
        const msg = (data && data.message) ? data.message : `Request failed (${response.status})`;
        throw new Error(msg);
    }
    return data;
}

function showToast(message, type = "info") {
    const container = document.getElementById("toast-container");
    const div = document.createElement("div");
    div.className = `toast toast-${type}`;
    div.textContent = message;
    container.appendChild(div);
    setTimeout(() => div.remove(), 4500);
}

// =====================================================================
// Dynamic Pricing & Rules Banner (Loaded from MySQL)
// =====================================================================
async function loadPricingRules() {
    try {
        const cfg = await apiFetch("/api/pricing/rules");
        activePricingRules = cfg;

        const day = new Date().getDay();
        const isWeekend = cfg.weekendPeakEnabled && (day === 0 || day === 6);

        document.getElementById("header-hours-info").textContent =
            `Operating Hours: ${String(cfg.openingHour).padStart(2, "0")}:00 - ${String(cfg.closingHour).padStart(2, "0")}:00 | Four-Wheeler Parking (Floors A & B)`;

        const rateBadge = document.getElementById("today-rate-badge");
        rateBadge.textContent = isWeekend
            ? `Today: Weekend Peak Rate (₹${cfg.peakHourlyRate}/hr)`
            : `Today: Weekday Standard Rate (₹${cfg.offPeakHourlyRate}/hr)`;
        rateBadge.className = `badge ${isWeekend ? "badge-peak" : "badge-info"}`;

        document.getElementById("rules-summary-grid").innerHTML = `
            <div class="rule-pill"><small>Mon–Fri Rate</small><strong>₹${cfg.offPeakHourlyRate} / hour</strong></div>
            <div class="rule-pill"><small>Sat &amp; Sun Peak</small><strong>₹${cfg.peakHourlyRate} / hour</strong></div>
            <div class="rule-pill"><small>Advance Booking Fee</small><strong>₹${cfg.reservationBaseFee} + hourly</strong></div>
            <div class="rule-pill"><small>Reservation Buffer</small><strong>${cfg.bufferMinutes} min before &amp; after</strong></div>
            <div class="rule-pill"><small>Time Intervals</small><strong>30-min slots (Min 1 hr)</strong></div>
            <div class="rule-pill"><small>Free Cancel Cutoff</small><strong>&ge; ${cfg.freeCancelCutoffMinutes} min before arrival</strong></div>
        `;

        document.getElementById("cancel-policy-banner").innerHTML =
            `Free cancellation (100% refund) is available at least <strong>${cfg.freeCancelCutoffMinutes} minutes (1 hour)</strong> before your scheduled arrival time. Cancelling within ${cfg.freeCancelCutoffMinutes} minutes forfeits the fee.`;

        populateReservationTimeDropdown();
    } catch (err) {
        showToast(err.message, "error");
    }
}

// =====================================================================
// CUSTOMER FLOW: Home, Book Reservation (Green/Red Blocks), Ticket, View, Cancel
// =====================================================================
function openCustomerHome() {
    updateCustomerServiceButtons();
    loadPricingRules();
    navigateTo("screen-customer-home");
}

function updateCustomerServiceButtons() {
    const lastCode = sessionStorage.getItem("lastBookedTicketCode");
    const cancelBtn = document.getElementById("btn-customer-cancel");
    if (lastCode) {
        cancelBtn.classList.remove("hidden");
    } else {
        cancelBtn.classList.add("hidden");
    }
}

function openCustomerReservation() {
    clearSelectedSlot();
    populateReservationTimeDropdown();
    refreshAdvancePreview();
    navigateTo("screen-customer-reservation");
}

function clearSelectedSlot() {
    selectedReservationSlot = "";
    document.getElementById("adv-selected-slot").value = "";
    document.getElementById("selected-slot-display").textContent = "None selected (click a green slot on the right)";
}

function selectReservableBlock(slotNumber) {
    selectedReservationSlot = slotNumber;
    document.getElementById("adv-selected-slot").value = slotNumber;
    document.getElementById("selected-slot-display").textContent = slotNumber;

    document.querySelectorAll(".res-slot-block.available").forEach(btn => {
        btn.classList.toggle("selected", btn.dataset.slot === slotNumber);
    });
}

async function refreshAdvancePreview() {
    const arrivalTime = getResolvedArrivalTime();
    const durationHours = parseInt(document.getElementById("adv-hours").value || "1", 10);
    if (!arrivalTime) {
        document.getElementById("advance-price-content").innerHTML = `<span class="muted">No booking window available for today.</span>`;
        document.getElementById("reservable-blocks-container").innerHTML = "";
        return;
    }

    try {
        const est = await apiFetch(`/api/pricing/estimate?bookingType=ADVANCE&arrivalTime=${encodeURIComponent(arrivalTime)}&durationHours=${durationHours}`);
        document.getElementById("advance-price-content").innerHTML = `
            <div class="price-highlight">₹${est.totalEstimatedAmount}</div>
            <p><strong>Rate Type:</strong> ${est.rateLabel}</p>
            <p><strong>Calculation:</strong> ${est.calculationFormula}</p>
            <div class="policy-warning">${est.cancellationPolicy}</div>
        `;
    } catch (err) {
        document.getElementById("advance-price-content").innerHTML = `<span class="muted">${err.message}</span>`;
    }

    await refreshReservableSlotBlocksOnly();
}

async function refreshReservableSlotBlocksOnly() {
    const arrivalTime = getResolvedArrivalTime();
    const durationHours = parseInt(document.getElementById("adv-hours").value || "1", 10);
    const container = document.getElementById("reservable-blocks-container");
    const hint = document.getElementById("adv-slot-availability-hint");
    if (!arrivalTime || !container) return;

    try {
        const slots = await apiFetch(`/api/slots/reservable/status?arrivalTime=${encodeURIComponent(arrivalTime)}&durationHours=${durationHours}`);
        const freeCount = slots.filter(s => s.available).length;

        // If the previously selected slot became booked, clear selection
        if (selectedReservationSlot && !slots.some(s => s.slotNumber === selectedReservationSlot && s.available)) {
            clearSelectedSlot();
        }

        hint.textContent = freeCount === 0
            ? "All 6 reservation slots are BOOKED for this window (including 30-min buffer). Choose another time."
            : `${freeCount} of ${slots.length} reservation slots available for ${arrivalTime} (+${durationHours}h). Click a green slot to select.`;

        // Group into Floor 1 (A101-A103) and Floor 2 (B101-B103)
        const floor1 = slots.filter(s => s.floorNumber === 1);
        const floor2 = slots.filter(s => s.floorNumber === 2);

        container.innerHTML = [
            renderFloorBlockGroup("Floor A (A101 – A103)", floor1),
            renderFloorBlockGroup("Floor B (B101 – B103)", floor2)
        ].join("");
    } catch (err) {
        hint.textContent = err.message;
        container.innerHTML = "";
    }
}

function renderFloorBlockGroup(title, floorSlots) {
    const blocksHtml = floorSlots.map(s => {
        if (s.available) {
            const isSelected = selectedReservationSlot === s.slotNumber ? "selected" : "";
            return `
                <button type="button"
                        class="res-slot-block available ${isSelected}"
                        data-slot="${s.slotNumber}"
                        onclick="selectReservableBlock('${s.slotNumber}')">
                    <span class="res-slot-code">${s.slotNumber}</span>
                    <span class="res-slot-sub">${isSelected ? "SELECTED" : "AVAILABLE"}</span>
                </button>
            `;
        }
        return `
            <button type="button"
                    class="res-slot-block booked"
                    disabled
                    title="${s.conflictInfo || s.statusLabel}">
                <span class="res-slot-code">${s.slotNumber}</span>
                <span class="res-slot-sub">${s.statusLabel}</span>
            </button>
        `;
    }).join("");

    return `
        <div class="floor-block-group">
            <div class="floor-block-title">${title}</div>
            <div class="reservable-grid">${blocksHtml}</div>
        </div>
    `;
}

async function submitAdvanceBooking(event) {
    event.preventDefault();
    const arrivalTime = getResolvedArrivalTime();
    if (!arrivalTime) {
        showToast("Parking is closed or no booking times remain today.", "error");
        return;
    }
    const chosenSlot = document.getElementById("adv-selected-slot").value;
    if (!chosenSlot) {
        showToast("Please select a green slot on the right before confirming the ticket.", "error");
        return;
    }

    const payload = {
        ownerName: document.getElementById("adv-name").value,
        ownerMobile: document.getElementById("adv-mobile").value,
        vehicleModel: document.getElementById("adv-model").value,
        vehicleNumber: document.getElementById("adv-number").value,
        slotNumber: chosenSlot,
        arrivalTime: arrivalTime,
        durationHours: parseInt(document.getElementById("adv-hours").value, 10)
    };

    try {
        const ticket = await apiFetch("/api/bookings/advance", {
            method: "POST",
            body: JSON.stringify(payload)
        });
        sessionStorage.setItem("lastBookedTicketCode", ticket.bookingCode);
        showToast(ticket.message, "success");
        renderReservationTicketScreen(ticket);
        document.getElementById("advance-form").reset();
        clearSelectedSlot();
        setDefaultDateAndTimeInputs();
        await refreshAll();
        navigateTo("screen-reservation-ticket");
    } catch (err) {
        showToast(err.message, "error");
        await refreshReservableSlotBlocksOnly();
    }
}

function buildOrangeReservationTicketHtml(t) {
    const timeDisplay = t.scheduledEnd
        ? `${formatDateTime(t.scheduledStart)} to ${formatTimeOnly(t.scheduledEnd)}`
        : formatDateTime(t.scheduledStart);
    const feeDisplay = t.finalAmount > 0 ? t.finalAmount : t.estimatedAmount;

    return `
        <div class="ticket-orange-box">
            <h3>Reservation Ticket</h3>
            <div class="ticket-kv-grid">
                <div class="ticket-kv"><small>Ticket-ID</small><strong>${t.bookingCode}</strong></div>
                <div class="ticket-kv"><small>Owner Name</small><strong>${t.ownerName}</strong></div>
                <div class="ticket-kv"><small>Vehicle Number</small><strong>${t.vehicleNumber}</strong></div>
                <div class="ticket-kv"><small>Assigned Slot</small><strong>${t.slotNumber} (Floor ${t.floorNumber})</strong></div>
                <div class="ticket-kv"><small>Booked Time</small><strong>${timeDisplay}</strong></div>
                <div class="ticket-kv"><small>Estimated Fee</small><strong>₹${feeDisplay}</strong></div>
            </div>
        </div>
    `;
}

function renderReservationTicketScreen(t) {
    const cfg = activePricingRules || {
        offPeakHourlyRate: 10, peakHourlyRate: 20, reservationBaseFee: 50,
        bufferMinutes: 30, freeCancelCutoffMinutes: 60
    };

    document.getElementById("reservation-ticket-view").innerHTML = buildOrangeReservationTicketHtml(t);

    document.getElementById("reservation-ticket-rules-list").innerHTML = `
        <li>Final fare is settled at the exit gate (+₹${cfg.offPeakHourlyRate}/hr Mon–Fri, +₹${cfg.peakHourlyRate}/hr Sat–Sun).</li>
        <li>Base reservation charge is ₹${cfg.reservationBaseFee}; extra hours parked are added at exit.</li>
        <li>A ${cfg.bufferMinutes}-minute buffer is protected before and after your booked slot.</li>
        <li>Free cancellation available up to ${cfg.freeCancelCutoffMinutes} minutes before arrival.</li>
    `;
}

function finishTicketAndGoCustomerHome() {
    openCustomerHome();
}

function openCustomerViewTicket() {
    const lastCode = sessionStorage.getItem("lastBookedTicketCode");
    const input = document.getElementById("view-ticket-code-input");
    const box = document.getElementById("view-ticket-result");
    if (lastCode) {
        input.value = lastCode;
        navigateTo("screen-customer-view-ticket");
        lookupTicketForView();
    } else {
        input.value = "";
        box.classList.add("hidden");
        box.innerHTML = "";
        navigateTo("screen-customer-view-ticket");
    }
}

async function lookupTicketForView() {
    const code = document.getElementById("view-ticket-code-input").value.trim();
    const box = document.getElementById("view-ticket-result");
    if (!code) {
        showToast("Please enter a Ticket ID.", "error");
        return;
    }

    try {
        const b = await apiFetch(`/api/bookings/${encodeURIComponent(code)}`);
        box.classList.remove("hidden");
        box.innerHTML = buildOrangeReservationTicketHtml(b) +
            `<p class="muted"><strong>Current Status:</strong> ${b.status}</p>`;
    } catch (err) {
        box.classList.add("hidden");
        showToast(err.message, "error");
    }
}

function openCustomerCancelTicket() {
    const lastCode = sessionStorage.getItem("lastBookedTicketCode");
    const input = document.getElementById("cancel-code-input");
    const box = document.getElementById("cancel-ticket-preview");
    if (lastCode) {
        input.value = lastCode;
        navigateTo("screen-customer-cancel");
        lookupTicketForCancel();
    } else {
        input.value = "";
        box.classList.add("hidden");
        navigateTo("screen-customer-cancel");
    }
}

async function lookupTicketForCancel() {
    const code = document.getElementById("cancel-code-input").value.trim();
    const box = document.getElementById("cancel-ticket-preview");
    if (!code) {
        showToast("Please enter a Reservation Ticket ID first.", "error");
        return;
    }

    try {
        const b = await apiFetch(`/api/bookings/${encodeURIComponent(code)}`);
        box.classList.remove("hidden");
        const refundNote = b.status !== "RESERVED"
            ? `<p class="muted">This booking has status <strong>${b.status}</strong> and cannot be cancelled.</p>`
            : (b.freeCancellationAvailable
                ? `<p style="color:#15803d;"><strong>Eligible for Free Cancellation:</strong> Full ₹${b.estimatedAmount} will be refunded.</p>`
                : `<p style="color:#b91c1c;"><strong>Within 1-Hour Cutoff:</strong> Cancelling now forfeits ₹${b.estimatedAmount} (No Refund).</p>`);

        box.innerHTML = `
            <h4>Ticket Found — ${b.bookingCode}</h4>
            <p><strong>Slot:</strong> ${b.slotNumber} (Floor ${b.floorNumber}) | <strong>Status:</strong> ${b.status}</p>
            <p><strong>Owner:</strong> ${b.ownerName} | <strong>Vehicle:</strong> ${b.vehicleNumber}</p>
            <p><strong>Booked Time:</strong> ${formatDateTime(b.scheduledStart)} &rarr; ${formatTimeOnly(b.scheduledEnd)}</p>
            <p><strong>Estimated Fee:</strong> ₹${b.estimatedAmount}</p>
            ${refundNote}
            ${b.status === "RESERVED" ? `
                <div class="ticket-actions">
                    <button type="button" class="btn btn-danger" onclick="confirmCancelFromCustomer('${b.bookingCode}', ${b.freeCancellationAvailable})">
                        Confirm Cancel Ticket
                    </button>
                </div>` : ""}
        `;
    } catch (err) {
        box.classList.add("hidden");
        showToast(err.message, "error");
    }
}

async function confirmCancelFromCustomer(bookingCode, freeAvailable) {
    const msg = freeAvailable
        ? `Cancel ${bookingCode}? You are at least 1 hour before arrival — full refund applies.`
        : `Less than 1 hour before arrival! Cancelling ${bookingCode} now gives NO refund. Proceed?`;
    if (!window.confirm(msg)) return;

    try {
        const res = await apiFetch(`/api/bookings/${encodeURIComponent(bookingCode)}/cancel`, { method: "POST" });
        showToast(res.message, "info");
        await refreshAll();
        await lookupTicketForCancel();
    } catch (err) {
        showToast(err.message, "error");
    }
}

// =====================================================================
// ADMIN FLOW
// =====================================================================
function openAdminCurrentBooking() {
    refreshAll();
    navigateTo("screen-admin-bookings");
}

function openGateEntry() {
    loadWalkInEstimate();
    navigateTo("screen-gate-entry");
}

async function loadWalkInEstimate() {
    try {
        const est = await apiFetch("/api/pricing/estimate?bookingType=WALK_IN&durationHours=1");
        document.getElementById("walkin-price-content").innerHTML = `
            <div class="price-highlight">₹${est.hourlyRate} / hour</div>
            <p><strong>Applied Rate:</strong> ${est.rateLabel}</p>
            <p class="muted" style="margin-top:6px;">Final fare is calculated at the Exit Gate based on hours parked (rounded up, minimum 1 hour).</p>
        `;
    } catch (err) {
        document.getElementById("walkin-price-content").textContent = err.message;
    }
}

async function submitWalkIn(event) {
    event.preventDefault();
    const payload = {
        ownerName: document.getElementById("wi-name").value,
        ownerMobile: document.getElementById("wi-mobile").value,
        vehicleCategory: "FOUR_WHEELER",
        vehicleModel: document.getElementById("wi-model").value,
        vehicleNumber: document.getElementById("wi-number").value
    };

    try {
        const ticket = await apiFetch("/api/bookings/walk-in", {
            method: "POST",
            body: JSON.stringify(payload)
        });
        showToast(ticket.message, "success");
        renderWalkInTicketScreen(ticket);
        document.getElementById("walkin-form").reset();
        await refreshAll();
        navigateTo("screen-walkin-ticket");
    } catch (err) {
        showToast(err.message, "error");
    }
}

function renderWalkInTicketScreen(t) {
    const cfg = activePricingRules || { offPeakHourlyRate: 10, peakHourlyRate: 20 };
    document.getElementById("walkin-ticket-view").innerHTML = `
        <div class="ticket-blue-box">
            <h3>Walk-In Parking Ticket</h3>
            <div class="ticket-kv-grid">
                <div class="ticket-kv"><small>Ticket-ID</small><strong>${t.bookingCode}</strong></div>
                <div class="ticket-kv"><small>Assigned Slot</small><strong>${t.slotNumber} (Floor ${t.floorNumber})</strong></div>
                <div class="ticket-kv"><small>Owner Name</small><strong>${t.ownerName}</strong></div>
                <div class="ticket-kv"><small>Vehicle Number</small><strong>${t.vehicleNumber}</strong></div>
                <div class="ticket-kv"><small>Entry Time</small><strong>${formatDateTime(t.actualEntryTime)}</strong></div>
                <div class="ticket-kv"><small>Estimated Price (1st Hr)</small><strong>₹${t.estimatedAmount} (₹${t.hourlyRate}/hr)</strong></div>
            </div>
        </div>
    `;

    document.getElementById("walkin-ticket-rules-list").innerHTML = `
        <li>Final fare is calculated at the <strong>Exit Gate</strong> when the vehicle leaves.</li>
        <li>Hourly pricing: <strong>₹${cfg.offPeakHourlyRate}/hour</strong> (Mon–Fri) and <strong>₹${cfg.peakHourlyRate}/hour</strong> (Sat &amp; Sun).</li>
        <li>Minimum billing is 1 hour; partial hours round up to the next hour.</li>
    `;
}

async function submitVehicleSearch(event) {
    event.preventDefault();
    const query = document.getElementById("search-vehicle-input").value.trim();
    if (!query) return;

    try {
        const b = await apiFetch(`/api/bookings/search?query=${encodeURIComponent(query)}`);
        document.getElementById("vehicle-search-result-box").innerHTML = `
            <div class="ticket-summary-box">
                <h3>Vehicle Found — Slot ${b.slotNumber} (Floor ${b.floorNumber})</h3>
                <div class="ticket-kv-grid">
                    <div class="ticket-kv"><small>Owner Name</small><strong>${b.ownerName} (${b.ownerMobile})</strong></div>
                    <div class="ticket-kv"><small>Vehicle Number</small><strong>${b.vehicleNumber}</strong></div>
                    <div class="ticket-kv"><small>Vehicle Model</small><strong>${b.vehicleModel}</strong></div>
                    <div class="ticket-kv"><small>Ticket / Booking ID</small><strong>${b.bookingCode}</strong></div>
                    <div class="ticket-kv"><small>Parked Floor</small><strong>Floor ${b.floorNumber}</strong></div>
                    <div class="ticket-kv"><small>Slot Number</small><strong>${b.slotNumber}</strong></div>
                    <div class="ticket-kv"><small>Booking Type / Status</small><strong>${b.bookingType} (${b.status})</strong></div>
                    <div class="ticket-kv"><small>Entry / Scheduled Time</small><strong>${formatDateTime(b.actualEntryTime || b.scheduledStart)}</strong></div>
                </div>
            </div>
        `;
        navigateTo("screen-admin-search-result");
    } catch (err) {
        showToast(err.message, "error");
    }
}

function openGateExit() {
    document.getElementById("exit-vehicle-input").value = "";
    const badge = document.getElementById("exit-found-badge");
    badge.textContent = "Waiting";
    badge.className = "badge badge-maintenance";
    document.getElementById("exit-fare-details").innerHTML =
        `<p class="muted">Find a parked vehicle on the left to calculate parking duration and total fare.</p>`;
    navigateTo("screen-gate-exit");
}

async function searchForExitPreview() {
    const query = document.getElementById("exit-vehicle-input").value.trim();
    const badge = document.getElementById("exit-found-badge");
    const detailsBox = document.getElementById("exit-fare-details");

    if (!query) {
        showToast("Please enter a Vehicle Number or Ticket ID.", "error");
        return;
    }

    try {
        const p = await apiFetch(`/api/bookings/exit-preview?query=${encodeURIComponent(query)}`);
        badge.textContent = "Found";
        badge.className = "badge badge-available";

        detailsBox.innerHTML = `
            <div class="ticket-kv-grid" style="margin-bottom:12px;">
                <div class="ticket-kv"><small>Ticket ID</small><strong>${p.bookingCode}</strong></div>
                <div class="ticket-kv"><small>Vehicle &amp; Owner</small><strong>${p.vehicleNumber} (${p.ownerName})</strong></div>
                <div class="ticket-kv"><small>Slot &amp; Floor</small><strong>${p.slotNumber} (Floor ${p.floorNumber})</strong></div>
                <div class="ticket-kv"><small>Type</small><strong>${p.bookingType}</strong></div>
                <div class="ticket-kv"><small>Arrival Time</small><strong>${formatDateTime(p.arrivalTime)}</strong></div>
                <div class="ticket-kv"><small>Current Exit Time</small><strong>${formatDateTime(p.previewExitTime)}</strong></div>
                <div class="ticket-kv"><small>Time Taken</small><strong>${p.parkedMinutes} min (${p.billableHours} billable hr${p.billableHours > 1 ? "s" : ""})</strong></div>
                <div class="ticket-kv"><small>Fare Calculation</small><strong>${p.fareBreakdown}</strong></div>
            </div>
            <div class="price-highlight">Total Fare: ₹${p.totalFare}</div>
            <button type="button" class="btn btn-success btn-lg" onclick="confirmVehicleExit('${p.bookingCode}')">
                Confirm and Exit
            </button>
        `;
    } catch (err) {
        badge.textContent = "Not Found";
        badge.className = "badge badge-occupied";
        detailsBox.innerHTML = `<p style="color:#b91c1c;"><strong>${err.message}</strong></p>`;
    }
}

async function confirmVehicleExit(bookingCode) {
    try {
        const res = await apiFetch(`/api/bookings/${encodeURIComponent(bookingCode)}/exit`, { method: "POST" });
        showToast(res.message, "success");

        const badge = document.getElementById("exit-found-badge");
        badge.textContent = "Exited & Recorded";
        badge.className = "badge badge-completed";

        document.getElementById("exit-fare-details").innerHTML = `
            <div class="ticket-summary-box">
                <h3>Exit Confirmed — ${res.bookingCode}</h3>
                <p><strong>Vehicle:</strong> ${res.vehicleNumber} | <strong>Slot Freed:</strong> ${res.slotNumber}</p>
                <p><strong>Arrival:</strong> ${formatDateTime(res.actualEntryTime)} | <strong>Exit:</strong> ${formatDateTime(res.actualExitTime)}</p>
                <div class="price-highlight">Settled Fare: ₹${res.finalAmount}</div>
                <p class="muted">Saved to MySQL parking_history for End-Day Report generation.</p>
            </div>
        `;
        document.getElementById("exit-vehicle-input").value = "";
        await refreshAll();
    } catch (err) {
        showToast(err.message, "error");
    }
}

function openAdminReport() {
    loadDailyReport();
    navigateTo("screen-admin-report");
}

async function loadDailyReport() {
    const dateVal = document.getElementById("report-date-input").value;
    const url = dateVal ? `/api/admin/reports/daily?date=${encodeURIComponent(dateVal)}` : "/api/admin/reports/daily";
    try {
        const rep = await apiFetch(url);
        document.getElementById("report-meta-info").textContent =
            `Saved on server to: ${rep.reportFilePath} | Entries: ${rep.totalEntries} | Total Revenue: ₹${rep.totalRevenue}`;
        document.getElementById("report-preview").textContent = rep.reportText;
    } catch (err) {
        showToast(err.message, "error");
    }
}

function downloadDailyReport() {
    const dateVal = document.getElementById("report-date-input").value;
    const url = dateVal
        ? `/api/admin/reports/daily/download?date=${encodeURIComponent(dateVal)}`
        : "/api/admin/reports/daily/download";
    window.location.href = url;
}

async function loadAdminDashboard() {
    try {
        const s = await apiFetch("/api/admin/dashboard");
        document.getElementById("kpi-total").textContent = s.totalSlots;
        document.getElementById("kpi-available").textContent = s.availableSlots;
        document.getElementById("kpi-reserved").textContent = s.reservedSlots;
        document.getElementById("kpi-occupied").textContent = s.occupiedSlots;
    } catch (err) {
        console.error(err);
    }
}

function getBookingStatusBadgeClass(status) {
    switch (status) {
        case "COMPLETED":  return "badge-status-completed";  // Green
        case "CANCELLED":  return "badge-status-cancelled";  // Red
        case "RESERVED":   return "badge-status-reserved";   // Orange
        case "CHECKED_IN": return "badge-status-checkedin";  // Yellow
        default:           return "badge-info";
    }
}

async function loadAdminBookings() {
    const status = document.getElementById("admin-status-filter").value;
    try {
        const list = await apiFetch(`/api/bookings?status=${encodeURIComponent(status)}`);
        const tbody = document.getElementById("admin-bookings-tbody");
        if (list.length === 0) {
            tbody.innerHTML = `<tr><td colspan="9" class="muted">No bookings match filter "${status}".</td></tr>`;
            return;
        }
        tbody.innerHTML = list.map(b => {
            const timeCol = b.actualEntryTime
                ? `In: ${formatDateTime(b.actualEntryTime)}${b.actualExitTime ? `<br>Out: ${formatDateTime(b.actualExitTime)}` : ""}`
                : `${formatDateTime(b.scheduledStart)} – ${formatDateTime(b.scheduledEnd)}`;
            const actions = [];
            if (b.status === "RESERVED") {
                actions.push(`<button type="button" class="btn btn-success btn-sm" onclick="adminCheckIn('${b.bookingCode}')">Check-In</button>`);
                actions.push(`<button type="button" class="btn btn-danger btn-sm" onclick="adminCancelBooking('${b.bookingCode}', ${b.freeCancellationAvailable})">Cancel</button>`);
            }
            if (b.status === "CHECKED_IN") {
                actions.push(`<button type="button" class="btn btn-primary btn-sm" onclick="adminExitBooking('${b.bookingCode}')">Exit</button>`);
            }
            return `
                <tr>
                    <td><strong>${b.bookingCode}</strong></td>
                    <td>${b.slotNumber}</td>
                    <td>${b.bookingType}</td>
                    <td>${b.ownerName}<br><small class="muted">${b.ownerMobile}</small></td>
                    <td>${b.vehicleNumber}<br><small class="muted">${b.vehicleModel}</small></td>
                    <td>${timeCol}</td>
                    <td><span class="badge ${getBookingStatusBadgeClass(b.status)}">${b.status}</span></td>
                    <td>₹${b.finalAmount > 0 ? b.finalAmount : b.estimatedAmount}</td>
                    <td class="action-cell">${actions.join("") || '<span class="muted">Settled</span>'}</td>
                </tr>
            `;
        }).join("");
    } catch (err) {
        console.error(err);
    }
}

async function adminCheckIn(bookingCode) {
    try {
        const res = await apiFetch(`/api/bookings/${encodeURIComponent(bookingCode)}/check-in`, { method: "POST" });
        showToast(res.message, "success");
        await refreshAll();
    } catch (err) {
        showToast(err.message, "error");
        await refreshAll();
    }
}

async function adminExitBooking(bookingCode) {
    try {
        const res = await apiFetch(`/api/bookings/${encodeURIComponent(bookingCode)}/exit`, { method: "POST" });
        showToast(res.message, "success");
        await refreshAll();
    } catch (err) {
        showToast(err.message, "error");
    }
}

async function adminCancelBooking(bookingCode, freeAvailable) {
    const msg = freeAvailable
        ? `Cancel ${bookingCode}? Full refund applies.`
        : `Within 1-hour cutoff! Cancelling ${bookingCode} forfeits the fee. Continue?`;
    if (!window.confirm(msg)) return;
    try {
        const res = await apiFetch(`/api/bookings/${encodeURIComponent(bookingCode)}/cancel`, { method: "POST" });
        showToast(res.message, "info");
        await refreshAll();
    } catch (err) {
        showToast(err.message, "error");
    }
}

function formatDateTime(iso) {
    if (!iso) return "-";
    return iso.replace("T", " ").substring(0, 16);
}

function formatTimeOnly(iso) {
    if (!iso) return "-";
    return iso.substring(11, 16);
}

// =====================================================================
// FLOATING AI PARKING ASSISTANT CHAT WIDGET
// =====================================================================
function toggleParkingChat() {
    const popup = document.getElementById("chat-popup");
    popup.classList.toggle("hidden");
    if (!popup.classList.contains("hidden")) {
        document.getElementById("chat-input").focus();
    }
}

function sendQuickChat(text) {
    sendParkingChatMessage(text);
}

function submitParkingChat(event) {
    event.preventDefault();
    const input = document.getElementById("chat-input");
    const text = input.value.trim();
    if (!text) return;
    input.value = "";
    sendParkingChatMessage(text);
}

async function sendParkingChatMessage(messageText) {
    const messagesBox = document.getElementById("chat-messages");

    const userBubble = document.createElement("div");
    userBubble.className = "chat-msg chat-msg-user";
    userBubble.textContent = messageText;
    messagesBox.appendChild(userBubble);

    const typingBubble = document.createElement("div");
    typingBubble.className = "chat-msg chat-msg-bot chat-typing";
    typingBubble.textContent = "Parking Assistant is thinking...";
    messagesBox.appendChild(typingBubble);
    messagesBox.scrollTop = messagesBox.scrollHeight;

    try {
        const res = await apiFetch("/api/chat", {
            method: "POST",
            body: JSON.stringify({ message: messageText })
        });
        typingBubble.classList.remove("chat-typing");
        typingBubble.textContent = res.reply;
    } catch (err) {
        typingBubble.classList.remove("chat-typing");
        typingBubble.textContent = "Sorry, I couldn't reach the assistant right now: " + err.message;
    }

    messagesBox.scrollTop = messagesBox.scrollHeight;
}
