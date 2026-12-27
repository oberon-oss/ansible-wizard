(() => {
    const hidePassword = (button, input) => {
        input.type = "password";
        button.setAttribute("aria-pressed", "false");
        button.setAttribute("aria-label", "Hold to show password");
    };

    document.querySelectorAll("[data-password-visibility]").forEach((button) => {
        const input = document.getElementById(button.dataset.passwordVisibility);
        if (!input) {
            return;
        }

        const showPassword = () => {
            input.type = "text";
            button.setAttribute("aria-pressed", "true");
            button.setAttribute("aria-label", "Release to hide password");
        };
        const concealPassword = () => hidePassword(button, input);
        const isRevealKey = (event) => event.key === " " || event.key === "Enter";

        button.addEventListener("pointerdown", (event) => {
            if (event.button !== 0) {
                return;
            }
            event.preventDefault();
            showPassword();
        });
        document.addEventListener("pointerup", concealPassword);
        document.addEventListener("pointercancel", concealPassword);
        button.addEventListener("keydown", (event) => {
            if (isRevealKey(event)) {
                event.preventDefault();
                showPassword();
            }
        });
        button.addEventListener("keyup", (event) => {
            if (isRevealKey(event)) {
                concealPassword();
            }
        });
        button.addEventListener("blur", concealPassword);
        window.addEventListener("blur", concealPassword);
        document.addEventListener("visibilitychange", () => {
            if (document.hidden) {
                concealPassword();
            }
        });
    });
})();