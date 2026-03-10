(function () {
    const quantityInputs = document.querySelectorAll(".js-cart-quantity");
    const totalPriceEl = document.getElementById("cartTotalPrice");
    const liveAlertEl = document.getElementById("cartLiveAlert");
    const cartStateMeta = document.getElementById("cartStateMeta");

    function moneyText(value) {
        const amount = Number(value || 0);
        return amount.toLocaleString("vi-VN") + " VNĐ";
    }

    function emitCartUpdated(totalQuantity) {
        window.dispatchEvent(new CustomEvent("cart:updated", {
            detail: {
                totalQuantity: Number(totalQuantity || 0)
            }
        }));
    }

    function showAlert(type, message) {
        if (!liveAlertEl || !message) {
            return;
        }
        liveAlertEl.innerHTML = "";
        const alert = document.createElement("div");
        alert.className = "alert alert-" + type;
        alert.textContent = message;
        liveAlertEl.appendChild(alert);
    }

    if (cartStateMeta) {
        emitCartUpdated(cartStateMeta.getAttribute("data-total-quantity"));
    }

    if (!quantityInputs.length) {
        return;
    }

    async function updateQuantity(input) {
        const itemId = input.getAttribute("data-id");
        if (!itemId) {
            return;
        }
        let nextQuantity = Number(input.value || 1);
        if (!Number.isFinite(nextQuantity) || nextQuantity < 1) {
            nextQuantity = 1;
        }
        input.value = String(nextQuantity);
        input.disabled = true;

        try {
            const response = await fetch("/cart/updateCart/" + encodeURIComponent(itemId) + "/" + nextQuantity, {
                method: "GET",
                headers: {
                    "X-Requested-With": "XMLHttpRequest"
                }
            });
            let payload = {};
            try {
                payload = await response.json();
            } catch (e) {
                payload = {};
            }
            if (!response.ok || !payload.success) {
                throw new Error(payload.message || "Không thể cập nhật số lượng.");
            }

            const appliedQuantity = Number(payload.appliedQuantity || 0);
            if (appliedQuantity <= 0) {
                const row = input.closest("tr");
                if (row) {
                    row.remove();
                }
                if (!document.querySelector(".js-cart-quantity")) {
                    emitCartUpdated(0);
                    window.location.reload();
                    return;
                }
            } else {
                input.value = String(appliedQuantity);
                const unitPrice = Number(input.getAttribute("data-unit-price") || 0);
                const lineTotalEl = input.closest("tr")?.querySelector(".js-line-total");
                if (lineTotalEl) {
                    lineTotalEl.textContent = moneyText(unitPrice * appliedQuantity);
                }
            }

            if (totalPriceEl && typeof payload.totalPrice === "number") {
                totalPriceEl.textContent = moneyText(payload.totalPrice);
            }
            emitCartUpdated(payload.totalQuantity);

            if (payload.message) {
                showAlert(payload.adjusted ? "warning" : "success", payload.message);
            }
        } catch (error) {
            showAlert("danger", error.message || "Không thể cập nhật số lượng. Vui lòng thử lại.");
        } finally {
            input.disabled = false;
        }
    }

    quantityInputs.forEach(function (input) {
        input.addEventListener("change", function () {
            updateQuantity(input);
        });
    });
})();
