(function () {
    const CART_QTY_KEY = "bookstore_cart_qty";
    const SEARCH_SUGGEST_API = "/api/landing/search-suggest";
    let currentCartQuantity = 0;

    function escapeHtml(value) {
        return String(value || "")
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/\"/g, "&quot;")
            .replace(/'/g, "&#039;");
    }

    function debounce(fn, waitMs) {
        let timer = null;
        return function debounced() {
            const args = arguments;
            clearTimeout(timer);
            timer = setTimeout(function () {
                fn.apply(null, args);
            }, waitMs);
        };
    }

    function normalizeQuantity(value) {
        const parsed = Number(value);
        if (!Number.isFinite(parsed) || parsed < 0) {
            return 0;
        }
        return Math.round(parsed);
    }

    function safeStorageGet(key) {
        try {
            return localStorage.getItem(key);
        } catch (e) {
            return null;
        }
    }

    function safeStorageSet(key, value) {
        try {
            localStorage.setItem(key, value);
        } catch (e) {
            // Ignore storage failures.
        }
    }

    function readStoredCartQuantity() {
        return normalizeQuantity(safeStorageGet(CART_QTY_KEY));
    }

    function readInitialCartQuantityFromDom() {
        const badge = document.querySelector("[data-cart-badge]");
        if (!badge) {
            return null;
        }

        const initialAttr = badge.getAttribute("data-cart-initial");
        if (initialAttr != null && initialAttr !== "") {
            return normalizeQuantity(initialAttr);
        }

        const text = badge.textContent == null ? "" : badge.textContent.trim();
        if (!text) {
            return 0;
        }
        return normalizeQuantity(text);
    }

    function renderCartBadges(quantity) {
        const safeQuantity = normalizeQuantity(quantity);
        document.querySelectorAll("[data-cart-badge]").forEach(function (badge) {
            badge.textContent = String(safeQuantity);
            if (badge.getAttribute("data-hide-when-zero") === "true") {
                badge.classList.toggle("d-none", safeQuantity <= 0);
            }
        });
    }

    function playCartBadgeBump() {
        document.querySelectorAll("[data-cart-badge]").forEach(function (badge) {
            badge.classList.remove("cart-badge-bump");
            void badge.offsetWidth;
            badge.classList.add("cart-badge-bump");
        });
    }

    function updateCartQuantity(quantity, options) {
        const safeQuantity = normalizeQuantity(quantity);
        const shouldAnimate = !(options && options.silent === true) && safeQuantity > currentCartQuantity;
        currentCartQuantity = safeQuantity;
        safeStorageSet(CART_QTY_KEY, String(safeQuantity));
        renderCartBadges(safeQuantity);
        if (shouldAnimate) {
            playCartBadgeBump();
        }
    }

    function findVisibleCartBadge() {
        const badges = Array.from(document.querySelectorAll("[data-cart-badge]"));
        if (!badges.length) {
            return null;
        }
        return badges.find(function (badge) {
            return badge.offsetParent !== null;
        }) || badges[0];
    }

    function flyToCart(sourceElement) {
        const badge = findVisibleCartBadge();
        if (!badge || !(sourceElement instanceof Element)) {
            return;
        }

        const sourceRect = sourceElement.getBoundingClientRect();
        const targetRect = badge.getBoundingClientRect();
        if (sourceRect.width <= 0 || sourceRect.height <= 0 || targetRect.width <= 0 || targetRect.height <= 0) {
            return;
        }

        const startX = sourceRect.left + sourceRect.width / 2;
        const startY = sourceRect.top + sourceRect.height / 2;
        const endX = targetRect.left + targetRect.width / 2;
        const endY = targetRect.top + targetRect.height / 2;

        const flyer = sourceElement.cloneNode(true);
        flyer.classList.add("cart-fly-item");
        flyer.style.left = sourceRect.left + "px";
        flyer.style.top = sourceRect.top + "px";
        flyer.style.width = sourceRect.width + "px";
        flyer.style.height = sourceRect.height + "px";
        document.body.appendChild(flyer);

        requestAnimationFrame(function () {
            flyer.style.transform = "translate(0px,0px) scale(0.86)";
            flyer.style.opacity = "0.95";
        });

        setTimeout(function () {
            flyer.style.transition = "transform 780ms cubic-bezier(0.2, 0.75, 0.2, 1), opacity 780ms ease";
            flyer.style.transform = "translate(" + (endX - startX) + "px," + (endY - startY) + "px) scale(0.18)";
            flyer.style.opacity = "0.12";
        }, 160);

        setTimeout(function () {
            flyer.remove();
        }, 1050);
    }

    function resolveCartFlySource(form, submitButton) {
        if (!(form instanceof Element)) {
            return submitButton instanceof Element ? submitButton : null;
        }

        const cardImage = form.closest(".book-card, .shop-card, .card")?.querySelector("img");
        if (cardImage instanceof Element) {
            return cardImage;
        }

        const detailImage = form.closest(".row, .container, main, body")?.querySelector(".detail-image");
        if (detailImage instanceof Element) {
            return detailImage;
        }

        if (submitButton instanceof Element) {
            return submitButton;
        }

        return form;
    }

    function setupHeaderSearchSuggest() {
        const form = document.getElementById("globalSearchForm");
        const input = document.getElementById("globalSearchInput");
        const suggestBox = document.getElementById("globalSearchSuggest");
        if (!form || !input || !suggestBox) {
            return;
        }

        form.addEventListener("submit", function (event) {
            const keyword = input.value == null ? "" : input.value.trim();
            if (!keyword) {
                event.preventDefault();
            }
        });

        const fetchSuggest = debounce(async function () {
            const keyword = input.value == null ? "" : input.value.trim();
            if (!keyword) {
                suggestBox.classList.remove("show");
                suggestBox.innerHTML = "";
                return;
            }
            try {
                const response = await fetch(SEARCH_SUGGEST_API + "?keyword=" + encodeURIComponent(keyword), {
                    method: "GET",
                    headers: {
                        "X-Requested-With": "XMLHttpRequest"
                    }
                });
                if (!response.ok) {
                    throw new Error("Cannot load search suggest.");
                }
                const suggestions = await response.json();
                if (!Array.isArray(suggestions) || suggestions.length === 0) {
                    suggestBox.classList.remove("show");
                    suggestBox.innerHTML = "";
                    return;
                }
                suggestBox.innerHTML = suggestions.map(function (item) {
                    return "<a class=\"suggest-item\" href=\"/books/" + encodeURIComponent(item.id) + "\">" +
                        "<strong>" + escapeHtml(item.title || "") + "</strong><br>" +
                        "<small>" + escapeHtml(item.author || "") + "</small>" +
                        "</a>";
                }).join("");
                suggestBox.classList.add("show");
            } catch (error) {
                suggestBox.classList.remove("show");
                suggestBox.innerHTML = "";
            }
        }, 220);

        input.addEventListener("input", fetchSuggest);

        document.addEventListener("click", function (event) {
            if (!suggestBox.contains(event.target) && event.target !== input) {
                suggestBox.classList.remove("show");
            }
        });
    }

    function setupAjaxAddToCart() {
        document.addEventListener("submit", async function (event) {
            const form = event.target;
            if (!(form instanceof HTMLFormElement)) {
                return;
            }
            if (form.getAttribute("data-ajax-add-to-cart") !== "true") {
                return;
            }

            const submitter = event.submitter;
            if (!(submitter instanceof HTMLElement) || submitter.dataset.ajaxAddToCart !== "true") {
                return;
            }
            event.preventDefault();

            const formData = new FormData(form);
            const submitButton = submitter || form.querySelector("button[type='submit']");
            if (submitButton) {
                submitButton.disabled = true;
            }
            try {
                const response = await fetch(form.action, {
                    method: "POST",
                    body: formData,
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
                    throw new Error(payload.message || "Cannot add to cart.");
                }
                flyToCart(resolveCartFlySource(form, submitButton));
                updateCartQuantity(payload.totalQuantity);
            } catch (error) {
                // Keep this action silent as requested.
            } finally {
                if (submitButton) {
                    submitButton.disabled = false;
                }
            }
        });
    }

    function setupCartUpdateListener() {
        window.addEventListener("cart:updated", function (event) {
            if (!event || !event.detail) {
                return;
            }
            updateCartQuantity(event.detail.totalQuantity);
        });
    }

    function setupCartSyncFromMeta() {
        const meta = document.getElementById("cartStateMeta");
        if (!meta) {
            return;
        }
        updateCartQuantity(meta.getAttribute("data-total-quantity"), { silent: true });
    }

    const initialDomQuantity = readInitialCartQuantityFromDom();
    if (initialDomQuantity != null) {
        updateCartQuantity(initialDomQuantity, { silent: true });
    } else {
        currentCartQuantity = readStoredCartQuantity();
        renderCartBadges(currentCartQuantity);
    }

    setupHeaderSearchSuggest();
    setupAjaxAddToCart();
    setupCartUpdateListener();
    setupCartSyncFromMeta();
})();
