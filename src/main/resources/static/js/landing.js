(function () {
    const body = document.body;
    const contentApi = body.getAttribute("data-landing-api");
    const searchApi = body.getAttribute("data-search-api");
    const isAuthenticated = body.getAttribute("data-authenticated") === "true";

    const navCategoryList = document.getElementById("navCategoryList");
    const newBooksGrid = document.getElementById("newBooksGrid");
    const economyBooksGrid = document.getElementById("economyBooksGrid");
    const featuredBooksSlider = document.getElementById("featuredBooksSlider");
    const scrollToTopBtn = document.getElementById("scrollToTop");

    const searchInput = document.getElementById("landingSearchInput");
    const suggestBox = document.getElementById("landingSuggest");

    const currencyFormatter = new Intl.NumberFormat("vi-VN", {
        style: "currency",
        currency: "VND",
        maximumFractionDigits: 0
    });

    function escapeHtml(value) {
        return String(value || "")
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/\"/g, "&quot;")
            .replace(/'/g, "&#039;");
    }

    function resolveImage(url) {
        if (!url || !url.trim()) {
            return "https://dummyimage.com/360x520/e6e6e6/555555&text=No+Image";
        }
        return url;
    }

    function createBookCard(book) {
        const price = currencyFormatter.format(book.price || 0);
        const isOutOfStock = !book.stock || book.stock <= 0;
        const buyLabel = isOutOfStock ? "Hết hàng" : "Mua ngay";
        const buyClass = isOutOfStock ? "book-buy-btn disabled" : "book-buy-btn";
        const categoryIdAttr = book.categoryId == null ? "" : String(book.categoryId);

        let actions = "";
        if (isAuthenticated) {
            if (isOutOfStock) {
                actions = "<span class=\"" + buyClass + "\">" + buyLabel + "</span>";
            } else {
                actions = [
                    "<form action=\"/books/add-to-cart\" method=\"post\" class=\"book-inline-form js-add-to-cart-form\" data-ajax-add-to-cart=\"true\">",
                    "<input type=\"hidden\" name=\"id\" value=\"" + encodeURIComponent(book.id) + "\">",
                    "<input type=\"hidden\" name=\"quantity\" value=\"1\">",
                    "<input type=\"hidden\" name=\"returnUrl\" value=\"/\">",
                    "<button type=\"submit\" data-ajax-add-to-cart=\"true\" class=\"book-buy-btn book-buy-btn-outline\">Thêm vào giỏ</button>",
                    "</form>",
                    "<form action=\"/books/buy-now\" method=\"post\" class=\"book-inline-form\">",
                    "<input type=\"hidden\" name=\"id\" value=\"" + encodeURIComponent(book.id) + "\">",
                    "<input type=\"hidden\" name=\"quantity\" value=\"1\">",
                    "<input type=\"hidden\" name=\"returnUrl\" value=\"/\">",
                    "<button type=\"submit\" class=\"book-buy-btn\">Mua ngay</button>",
                    "</form>"
                ].join("");
            }
        } else {
            actions = "<a class=\"" + buyClass + "\" href=\"" + (isOutOfStock ? "#" : "/login") + "\">" + buyLabel + "</a>";
        }

        return [
            "<article class=\"book-card\" data-category-id=\"" + escapeHtml(categoryIdAttr) + "\">",
            "<a href=\"/books/" + encodeURIComponent(book.id) + "\"><img class=\"book-image\" src=\"" + escapeHtml(resolveImage(book.imageUrl)) + "\" alt=\"" + escapeHtml(book.title) + "\"></a>",
            "<div class=\"book-body\">",
            "<span class=\"book-category\">" + escapeHtml(book.category || "Danh mục chung") + "</span>",
            "<a class=\"book-title\" href=\"/books/" + encodeURIComponent(book.id) + "\">" + escapeHtml(book.title) + "</a>",
            "<p class=\"book-author\">" + escapeHtml(book.author || "Đang cập nhật") + "</p>",
            "<div class=\"book-bottom stack\">",
            "<span class=\"book-price\">" + price + "</span>",
            "<div class=\"book-actions\">" + actions + "</div>",
            "</div>",
            "</div>",
            "</article>"
        ].join("");
    }

    function renderBooks(container, books) {
        if (!container) {
            return;
        }
        if (!Array.isArray(books) || books.length === 0) {
            container.innerHTML = "<p>Chưa có dữ liệu sách.</p>";
            return;
        }
        container.innerHTML = books.map(createBookCard).join("");
    }

    function renderCategoryFilters(categories, onFilter) {
        if (!navCategoryList) {
            return;
        }
        const chips = ["<button class=\"nav-chip active\" type=\"button\" data-category-id=\"\">Tất cả danh mục</button>"];
        if (Array.isArray(categories)) {
            categories.forEach(function (category) {
                chips.push("<button class=\"nav-chip\" type=\"button\" data-category-id=\"" +
                    escapeHtml(category.id) + "\">" + escapeHtml(category.name) + "</button>");
            });
        }
        navCategoryList.innerHTML = chips.join("");

        const chipElements = navCategoryList.querySelectorAll(".nav-chip");
        chipElements.forEach(function (chip) {
            chip.addEventListener("click", function () {
                chipElements.forEach(function (item) {
                    item.classList.remove("active");
                });
                chip.classList.add("active");
                const categoryId = chip.getAttribute("data-category-id");
                onFilter(categoryId ? Number(categoryId) : null);
            });
        });
    }

    function filterBooksByCategory(books, categoryId) {
        if (!Array.isArray(books)) {
            return [];
        }
        if (categoryId == null) {
            return books;
        }
        return books.filter(function (book) {
            return Number(book.categoryId) === Number(categoryId);
        });
    }

    async function loadLandingContent() {
        if (!contentApi) {
            return;
        }
        try {
            const response = await fetch(contentApi, {
                method: "GET",
                headers: {
                    "X-Requested-With": "XMLHttpRequest"
                }
            });
            if (!response.ok) {
                throw new Error("Cannot load landing content: " + response.status);
            }
            const payload = await response.json();
            const allSections = {
                newBooks: Array.isArray(payload.newBooks) ? payload.newBooks : [],
                economyBooks: Array.isArray(payload.economyBooks) ? payload.economyBooks : [],
                featuredBooks: Array.isArray(payload.featuredBooks) ? payload.featuredBooks : []
            };

            const renderWithCategory = function (categoryId) {
                renderBooks(newBooksGrid, filterBooksByCategory(allSections.newBooks, categoryId));
                renderBooks(economyBooksGrid, filterBooksByCategory(allSections.economyBooks, categoryId));
                renderBooks(featuredBooksSlider, filterBooksByCategory(allSections.featuredBooks, categoryId));
            };

            renderCategoryFilters(payload.navigationCategories, renderWithCategory);
            renderWithCategory(null);
        } catch (error) {
            renderBooks(newBooksGrid, []);
            renderBooks(economyBooksGrid, []);
            renderBooks(featuredBooksSlider, []);
            console.error(error);
        }
    }

    function setupScrollToTop() {
        if (!scrollToTopBtn) {
            return;
        }
        window.addEventListener("scroll", function () {
            if (window.scrollY > 280) {
                scrollToTopBtn.classList.add("show");
            } else {
                scrollToTopBtn.classList.remove("show");
            }
        });
        scrollToTopBtn.addEventListener("click", function () {
            window.scrollTo({
                top: 0,
                behavior: "smooth"
            });
        });
    }

    function setupSearchSuggest() {
        if (!searchInput || !suggestBox || !searchApi) {
            return;
        }

        let timerId = null;
        searchInput.addEventListener("input", function () {
            clearTimeout(timerId);
            const keyword = searchInput.value.trim();
            if (!keyword) {
                suggestBox.classList.remove("show");
                suggestBox.innerHTML = "";
                return;
            }

            timerId = setTimeout(async function () {
                try {
                    const url = searchApi + "?keyword=" + encodeURIComponent(keyword);
                    const response = await fetch(url, {
                        method: "GET",
                        headers: {
                            "X-Requested-With": "XMLHttpRequest"
                        }
                    });
                    if (!response.ok) {
                        throw new Error("Suggest API failed: " + response.status);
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
                    console.error(error);
                }
            }, 220);
        });

        document.addEventListener("click", function (event) {
            if (!suggestBox.contains(event.target) && event.target !== searchInput) {
                suggestBox.classList.remove("show");
            }
        });
    }

    setupScrollToTop();
    setupSearchSuggest();
    loadLandingContent();
})();
