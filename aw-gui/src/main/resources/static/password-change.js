(() => {
    const form = document.querySelector("#password-change-form");
    if (!form) {
        return;
    }

    const currentPassword = form.querySelector("#currentPassword");
    const newPassword = form.querySelector("#newPassword");
    const confirmPassword = form.querySelector("#confirmPassword");
    const submitButton = form.querySelector("#change-password-submit");
    const mismatchMessage = form.querySelector("#password-mismatch-message");
    const requirements = [...document.querySelectorAll(".password-requirement")];

    const isRequirementMet = (requirement, codePoints) => {
        if (requirement.dataset.rule === "length") {
            return codePoints.length >= Number(requirement.dataset.minimum)
                    && codePoints.length <= Number(requirement.dataset.maximum);
        }

        const allowedCharacters = new Set(requirement.dataset.characters);
        const matchingCharacters = codePoints.filter((character) => allowedCharacters.has(character));
        return matchingCharacters.length >= Number(requirement.dataset.minimum);
    };

    const updatePasswordRequirements = () => {
        const codePoints = [...newPassword.value];
        let allRequirementsMet = requirements.length > 0;

        requirements.forEach((requirement) => {
            const isMet = isRequirementMet(requirement, codePoints);
            const indicator = requirement.querySelector(".requirement-indicator");
            indicator.textContent = isMet ? "✓" : "✗";
            indicator.classList.toggle("met", isMet);
            indicator.setAttribute("aria-label", isMet ? "Satisfied" : "Not satisfied");
            allRequirementsMet = allRequirementsMet && isMet;
        });

        const passwordsMatch = newPassword.value !== "" && newPassword.value === confirmPassword.value;
        mismatchMessage.hidden = confirmPassword.value === "" || passwordsMatch;
        submitButton.disabled = currentPassword.value === "" || !passwordsMatch
                || (requirements.length > 0 && !allRequirementsMet);
    };

    [currentPassword, newPassword, confirmPassword].forEach((input) => {
        input.addEventListener("input", updatePasswordRequirements);
    });
    updatePasswordRequirements();
})();