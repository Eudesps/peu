(() => {
	const pages = [...document.querySelectorAll("[data-page]")];
	const pageLinks = [...document.querySelectorAll("[data-page-link]")];
	const currentPageLabel = document.querySelector("#current-page-label");
	const mainContent = document.querySelector("#main-content");
	const sidebar = document.querySelector("#sidebar");
	const menuToggle = document.querySelector("#menu-toggle");
	const sidebarBackdrop = document.querySelector("#sidebar-backdrop");
	const accountName = document.querySelector("#account-name");

	function pageIdFromHash() {
		const requestedPage = window.location.hash.slice(1);
		return pages.some((page) => page.dataset.page === requestedPage) ? requestedPage : "inicio";
	}

	function closeMenu({ returnFocus = false } = {}) {
		sidebar.classList.remove("is-open");
		menuToggle.setAttribute("aria-expanded", "false");
		menuToggle.setAttribute("aria-label", "Abrir menu");
		sidebarBackdrop.hidden = true;
		if (returnFocus) {
			menuToggle.focus();
		}
	}

	function showPage({ focusHeading = false } = {}) {
		const activePageId = pageIdFromHash();
		const activePage = pages.find((page) => page.dataset.page === activePageId);
		const heading = activePage.querySelector("h1");

		pages.forEach((page) => {
			page.hidden = page !== activePage;
		});

		pageLinks.forEach((link) => {
			if (link.dataset.pageLink === activePageId) {
				link.setAttribute("aria-current", "page");
			} else {
				link.removeAttribute("aria-current");
			}
		});

		currentPageLabel.textContent = heading.textContent;
		document.title = `${heading.textContent} | Organiza`;
		closeMenu();

		if (focusHeading) {
			heading.focus({ preventScroll: true });
		}
	}

	async function carregarContaAtual() {
		try {
			const response = await fetch("/api/v1/auth/me", {
				credentials: "same-origin",
				cache: "no-store",
				headers: { Accept: "application/json" },
			});

			if (response.status === 401) {
				accountName.textContent = "Sessão não iniciada";
				return;
			}

			if (!response.ok) {
				accountName.textContent = "API indisponível";
				return;
			}

			const account = await response.json();
			accountName.textContent = account.nome || "Conta conectada";
		} catch {
			accountName.textContent = "API indisponível";
		}
	}

	pageLinks.forEach((link) => {
		link.addEventListener("click", () => {
			window.requestAnimationFrame(() => showPage({ focusHeading: true }));
		});
	});

	window.addEventListener("hashchange", () => showPage({ focusHeading: true }));

	menuToggle.addEventListener("click", () => {
		const isOpen = menuToggle.getAttribute("aria-expanded") === "true";
		menuToggle.setAttribute("aria-expanded", String(!isOpen));
		menuToggle.setAttribute("aria-label", isOpen ? "Abrir menu" : "Fechar menu");
		sidebar.classList.toggle("is-open", !isOpen);
		sidebarBackdrop.hidden = isOpen;
	});

	sidebarBackdrop.addEventListener("click", () => closeMenu({ returnFocus: true }));
	document.addEventListener("keydown", (event) => {
		if (event.key === "Escape" && menuToggle.getAttribute("aria-expanded") === "true") {
			closeMenu({ returnFocus: true });
		}
	});

	showPage();
	carregarContaAtual();
})();
