(() => {
    const dialog = document.querySelector("#logout-confirmation");
    if (!dialog) {
        return;
    }

    document.querySelectorAll("[data-open-logout]").forEach((button) => {
        button.addEventListener("click", () => {
            dialog.showModal();
            const menu = button.closest("details");
            if (menu) {
                menu.open = false;
            }
        });
    });
})();