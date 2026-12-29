(() => {
    const logoutDialog = document.querySelector("#logout-confirmation");
    if (logoutDialog) {
        document.querySelectorAll("[data-open-logout]").forEach((button) => {
            button.addEventListener("click", () => {
                logoutDialog.showModal();
                const menu = button.closest("details");
                if (menu) {
                    menu.open = false;
                }
            });
        });
    }

    const configToggle = document.querySelector("[data-toggle-admin-config]");
    if (configToggle) {
        const subitems = document.getElementById(configToggle.getAttribute("aria-controls"));
        if (subitems) {
            configToggle.addEventListener("click", () => {
                const willExpand = subitems.hidden;
                subitems.hidden = !willExpand;
                configToggle.setAttribute("aria-expanded", String(willExpand));
            });
        }
    }

    document.querySelectorAll("[data-open-admin-dialog]").forEach((button) => {
        const dialog = document.querySelector(`#${button.dataset.openAdminDialog}-dialog`);
        if (dialog) {
            button.addEventListener("click", () => dialog.showModal());
        }
    });

    document.querySelectorAll("[data-close-admin-dialog]").forEach((button) => {
        button.addEventListener("click", () => button.closest("dialog").close());
    });

    const usersDialog = document.querySelector("#users-dialog");
    const createUserDialog = document.querySelector("#create-user-dialog");
    const editUserDialog = document.querySelector("#edit-user-dialog");
    const userRolesDialog = document.querySelector("#user-roles-dialog");
    const deleteUserDialog = document.querySelector("#delete-user-dialog");
    const disableUserDialog = document.querySelector("#disable-user-dialog");
    if (usersDialog && createUserDialog && editUserDialog && deleteUserDialog) {
        const reopenUsersDialog = () => window.requestAnimationFrame(() => usersDialog.showModal());
        [createUserDialog, editUserDialog].forEach((dialog) => {
            dialog.querySelector("[data-cancel-user-form]").addEventListener("click", () => {
                dialog.close();
                reopenUsersDialog();
            });
            dialog.addEventListener("cancel", reopenUsersDialog);
        });

        const editUserForm = editUserDialog.querySelector("#edit-user-form");
        [createUserDialog, editUserDialog].forEach((dialog) => {
            dialog.addEventListener("keydown", (event) => {
                if (event.key !== "Tab") {
                    return;
                }
                const focusableElements = dialog.querySelectorAll(
                        'a[href], button:not([disabled]), input:not([disabled]):not([type="hidden"]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex^="-"])'
                );
                const firstElement = focusableElements[0];
                const lastElement = focusableElements[focusableElements.length - 1];
                if (event.shiftKey && document.activeElement === firstElement) {
                    event.preventDefault();
                    lastElement.focus();
                } else if (!event.shiftKey && document.activeElement === lastElement) {
                    event.preventDefault();
                    firstElement.focus();
                }
            });
        });

        const setEditUser = (user) => {
            editUserForm.elements.username.value = user.username;
            editUserForm.querySelector("#edit-user-username").value = user.username;
            editUserForm.querySelector("#edit-user-first-name").value = user.firstName;
            editUserForm.querySelector("#edit-user-last-name").value = user.lastName;
            editUserForm.querySelector("#edit-user-email").value = user.email;
            setUserRoleInputs(editUserForm, user.roles);
        };

        const setUserRoleInputs = (form, roles) => {
            const roleInputs = form.querySelector("[data-user-role-inputs]");
            roleInputs.replaceChildren(...roles.map((role) => {
                const input = document.createElement("input");
                input.type = "hidden";
                input.name = "roles";
                input.value = role;
                return input;
            }));
        };

        document.querySelectorAll("[data-edit-user]").forEach((button) => {
            button.addEventListener("click", () => {
                const userData = button.closest("[data-user-row]").dataset;
                setEditUser({
                    username: userData.username,
                    firstName: userData.firstName,
                    lastName: userData.lastName,
                    email: userData.email,
                    enabled: userData.enabled === "true",
                    roles: userData.roles ? userData.roles.split(",").filter(Boolean) : []
                });
                usersDialog.close();
                window.requestAnimationFrame(() => editUserDialog.showModal());
            });
        });

        document.querySelectorAll("[data-delete-user]").forEach((button) => {
            button.addEventListener("click", () => {
                const username = button.closest("[data-user-row]").dataset.username;
                deleteUserDialog.querySelector("#delete-user-form").elements.username.value = username;
                deleteUserDialog.querySelector("#delete-user-name").textContent = username;
                usersDialog.close();
                window.requestAnimationFrame(() => deleteUserDialog.showModal());
            });
        });

        deleteUserDialog.querySelector("[data-cancel-user-delete]").addEventListener("click", () => {
            deleteUserDialog.close();
            reopenUsersDialog();
        });
        deleteUserDialog.addEventListener("cancel", reopenUsersDialog);

        document.querySelectorAll("[data-open-create-user]").forEach((button) => {
            button.addEventListener("click", () => {
                usersDialog.close();
                window.requestAnimationFrame(() => createUserDialog.showModal());
            });
        });

        if (userRolesDialog) {
            const availableRoles = userRolesDialog.querySelector("#available-user-roles");
            const assignedRoles = userRolesDialog.querySelector("#assigned-user-roles");
            const addRolesButton = userRolesDialog.querySelector("[data-add-user-roles]");
            const removeRolesButton = userRolesDialog.querySelector("[data-remove-user-roles]");
            const roleCatalog = Array.from(availableRoles.options, (option) => ({
                name: option.value,
                label: option.textContent
            }));
            let activeUserForm = null;

            const updateTransferButtons = () => {
                addRolesButton.disabled = availableRoles.selectedOptions.length === 0;
                const selectedAssignedRoles = Array.from(assignedRoles.selectedOptions);
                removeRolesButton.disabled = selectedAssignedRoles.every((option) => option.value === "user");
            };

            const moveSelectedRoles = (source, destination, keepUserRole) => {
                Array.from(source.selectedOptions).forEach((option) => {
                    if (!keepUserRole || option.value !== "user") {
                        destination.append(option);
                    }
                });
                updateTransferButtons();
            };

            [availableRoles, assignedRoles].forEach((select) => {
                select.addEventListener("change", updateTransferButtons);
            });
            addRolesButton.addEventListener("click", () => moveSelectedRoles(availableRoles, assignedRoles, false));
            removeRolesButton.addEventListener("click", () => moveSelectedRoles(assignedRoles, availableRoles, true));

            document.querySelectorAll("[data-open-user-roles]").forEach((button) => {
                button.addEventListener("click", () => {
                    activeUserForm = button.closest("form");
                    const roleInputContainer = activeUserForm.querySelector("[data-user-role-inputs]");
                    let selectedRoles = Array.from(roleInputContainer.querySelectorAll('input[name="roles"]'),
                            (input) => input.value);
                    if (selectedRoles.length === 0 && activeUserForm === editUserForm) {
                        const username = editUserForm.elements.username.value;
                        const userRow = Array.from(document.querySelectorAll("[data-user-row]")).find(
                                (row) => row.dataset.username === username);
                        selectedRoles = userRow?.dataset.roles
                                ? userRow.dataset.roles.split(",").filter(Boolean)
                                : [];
                    } else if (selectedRoles.length === 0) {
                        selectedRoles = ["user"];
                    }

                    const selectedRoleSet = new Set(selectedRoles);
                    availableRoles.replaceChildren();
                    assignedRoles.replaceChildren();
                    roleCatalog.forEach((role) => {
                        const option = document.createElement("option");
                        option.value = role.name;
                        option.textContent = role.label;
                        (selectedRoleSet.has(role.name) ? assignedRoles : availableRoles).append(option);
                    });
                    const username = activeUserForm.elements.username
                            ? activeUserForm.elements.username.value
                            : activeUserForm.querySelector('[name="username"]').value;
                    userRolesDialog.querySelector("#user-roles-dialog-user").textContent = username
                            ? `Managing roles for ${username}`
                            : "Choose roles for the new user";
                    updateTransferButtons();
                    userRolesDialog.showModal();
                });
            });

            userRolesDialog.querySelector("[data-cancel-user-roles]").addEventListener("click", () => {
                userRolesDialog.close();
                activeUserForm = null;
            });
            userRolesDialog.querySelector("[data-apply-user-roles]").addEventListener("click", () => {
                if (activeUserForm) {
                    setUserRoleInputs(activeUserForm, Array.from(assignedRoles.options, (option) => option.value));
                }
                userRolesDialog.close();
                activeUserForm = null;
            });
            userRolesDialog.addEventListener("cancel", () => {
                activeUserForm = null;
            });
            userRolesDialog.addEventListener("keydown", (event) => {
                if (event.key !== "Tab") {
                    return;
                }
                const focusableElements = userRolesDialog.querySelectorAll(
                        'button:not([disabled]), select:not([disabled]), [tabindex]:not([tabindex^="-"])'
                );
                const firstElement = focusableElements[0];
                const lastElement = focusableElements[focusableElements.length - 1];
                if (event.shiftKey && document.activeElement === firstElement) {
                    event.preventDefault();
                    lastElement.focus();
                } else if (!event.shiftKey && document.activeElement === lastElement) {
                    event.preventDefault();
                    firstElement.focus();
                }
            });
        }
    }

    const rolesDialog = document.querySelector("#roles-dialog");
    const createRoleDialog = document.querySelector("#create-role-dialog");
    const editRoleDialog = document.querySelector("#edit-role-dialog");
    const deleteRoleDialog = document.querySelector("#delete-role-dialog");
    const roleUsersDialog = document.querySelector("#role-users-dialog");
    if (rolesDialog && createRoleDialog && editRoleDialog && deleteRoleDialog && roleUsersDialog) {
        const reopenRolesDialog = () => window.requestAnimationFrame(() => rolesDialog.showModal());
        const containTabFocus = (dialog) => {
            dialog.addEventListener("keydown", (event) => {
                if (event.key !== "Tab") {
                    return;
                }
                const focusableElements = dialog.querySelectorAll(
                        'a[href], button:not([disabled]), input:not([disabled]):not([type="hidden"]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex^="-"])'
                );
                const firstElement = focusableElements[0];
                const lastElement = focusableElements[focusableElements.length - 1];
                if (event.shiftKey && document.activeElement === firstElement) {
                    event.preventDefault();
                    lastElement.focus();
                } else if (!event.shiftKey && document.activeElement === lastElement) {
                    event.preventDefault();
                    firstElement.focus();
                }
            });
        };

        [rolesDialog, roleUsersDialog, createRoleDialog, editRoleDialog, deleteRoleDialog].forEach(containTabFocus);
        [createRoleDialog, editRoleDialog].forEach((dialog) => {
            dialog.querySelector("[data-cancel-role-form]").addEventListener("click", () => {
                dialog.close();
                reopenRolesDialog();
            });
            dialog.addEventListener("cancel", reopenRolesDialog);
        });

        document.querySelectorAll("[data-open-create-role]").forEach((button) => {
            button.addEventListener("click", () => {
                rolesDialog.close();
                window.requestAnimationFrame(() => createRoleDialog.showModal());
            });
        });

        const editRoleForm = editRoleDialog.querySelector("#edit-role-form");
        document.querySelectorAll("[data-edit-role]").forEach((button) => {
            button.addEventListener("click", () => {
                const roleData = button.closest("[data-role-row]").dataset;
                editRoleForm.elements.originalName.value = roleData.roleName;
                const roleNameInput = editRoleForm.querySelector("#edit-role-name");
                roleNameInput.value = roleData.roleName;
                roleNameInput.readOnly = roleData.roleName === "user";
                editRoleForm.querySelector("#edit-role-description").value = roleData.roleDescription;
                rolesDialog.close();
                window.requestAnimationFrame(() => editRoleDialog.showModal());
            });
        });

        document.querySelectorAll("[data-delete-role]").forEach((button) => {
            button.addEventListener("click", () => {
                const roleName = button.closest("[data-role-row]").dataset.roleName;
                deleteRoleDialog.querySelector("#delete-role-form").elements.roleName.value = roleName;
                deleteRoleDialog.querySelector("#delete-role-name").textContent = roleName;
                rolesDialog.close();
                window.requestAnimationFrame(() => deleteRoleDialog.showModal());
            });
        });

        deleteRoleDialog.querySelector("[data-cancel-role-delete]").addEventListener("click", () => {
            deleteRoleDialog.close();
            reopenRolesDialog();
        });
        deleteRoleDialog.addEventListener("cancel", reopenRolesDialog);

        const roleUsersList = roleUsersDialog.querySelector("[data-role-users-list]");
        const noRoleUsersMessage = roleUsersDialog.querySelector("[data-no-role-users]");
        document.querySelectorAll("[data-show-role-users]").forEach((button) => {
            button.addEventListener("click", () => {
                const roleName = button.closest("[data-role-row]").dataset.roleName;
                const assignedUsers = Array.from(document.querySelectorAll("[data-user-row]")).filter((userRow) =>
                        userRow.dataset.roles.split(",").includes(roleName));
                roleUsersList.replaceChildren(...assignedUsers.map((userRow) => {
                    const userData = userRow.dataset;
                    const row = document.createElement("tr");
                    row.className = "user-list-row role-assigned-user-row";
                    [userData.username, userData.firstName, userData.lastName, userData.email,
                        userData.enabled === "true" ? "Enabled" : "Disabled"].forEach((value) => {
                        const cell = document.createElement("td");
                        cell.textContent = value;
                        row.append(cell);
                    });
                    return row;
                }));
                noRoleUsersMessage.hidden = assignedUsers.length > 0;
                roleUsersDialog.querySelector("#role-users-dialog-role").textContent = `Role: ${roleName}`;
                rolesDialog.close();
                window.requestAnimationFrame(() => roleUsersDialog.showModal());
            });
        });

        roleUsersDialog.querySelector("[data-close-role-users]").addEventListener("click", () => {
            roleUsersDialog.close();
            reopenRolesDialog();
        });
        roleUsersDialog.addEventListener("cancel", reopenRolesDialog);
    }

    if (disableUserDialog) {
        let pendingDisableForm = null;
        document.querySelectorAll("[data-toggle-user-enabled]").forEach((form) => {
            form.addEventListener("submit", (event) => {
                if (form.dataset.currentEnabled !== "true") {
                    return;
                }
                event.preventDefault();
                pendingDisableForm = form;
                disableUserDialog.querySelector("#disable-user-name").textContent = form.elements.username.value;
                disableUserDialog.showModal();
            });
        });

        disableUserDialog.querySelector("[data-cancel-user-disable]").addEventListener("click", () => {
            pendingDisableForm = null;
            disableUserDialog.close();
        });
        disableUserDialog.addEventListener("cancel", () => {
            pendingDisableForm = null;
        });
        disableUserDialog.querySelector("[data-confirm-user-disable]").addEventListener("click", () => {
            if (pendingDisableForm) {
                const form = pendingDisableForm;
                pendingDisableForm = null;
                form.dataset.currentEnabled = "false";
                disableUserDialog.close();
                form.requestSubmit();
            }
        });
    }

    const unsavedChangesDialog = document.querySelector("#unsaved-changes-dialog");
    if (unsavedChangesDialog) {
        let dialogToClose = null;
        const settingsDialogs = document.querySelectorAll(".settings-dialog");
        const initialFormValues = new WeakMap();
        const formValues = (form) => JSON.stringify(Array.from(form.elements, (element) => [element.name, element.value]));

        const requestSettingsDialogClose = (dialog) => {
            const form = dialog.querySelector("form");
            if (formValues(form) === initialFormValues.get(dialog)) {
                dialog.close();
                return;
            }
            dialogToClose = dialog;
            unsavedChangesDialog.showModal();
        };

        settingsDialogs.forEach((dialog) => {
            const form = dialog.querySelector("form");
            initialFormValues.set(dialog, formValues(form));
            dialog.querySelector("[data-cancel-settings]").addEventListener("click", () => {
                requestSettingsDialogClose(dialog);
            });
            dialog.addEventListener("cancel", (event) => {
                event.preventDefault();
                requestSettingsDialogClose(dialog);
            });
        });

        unsavedChangesDialog.querySelector("[data-keep-editing]").addEventListener("click", () => {
            unsavedChangesDialog.close();
            dialogToClose = null;
        });
        unsavedChangesDialog.querySelector("[data-discard-settings]").addEventListener("click", () => {
            if (dialogToClose) {
                dialogToClose.querySelector("form").reset();
                dialogToClose.close();
                dialogToClose = null;
            }
            unsavedChangesDialog.close();
        });
    }

    document.querySelectorAll('dialog[data-show-on-load="true"]').forEach((dialog) => dialog.showModal());

    const profileSettingsDialog = document.querySelector("#profile-settings-dialog");
    if (profileSettingsDialog) {
        document.querySelectorAll("[data-open-profile-settings]").forEach((button) => {
            button.addEventListener("click", () => {
                const menu = button.closest("details");
                if (menu) {
                    menu.open = false;
                }
                window.requestAnimationFrame(() => profileSettingsDialog.showModal());
            });
        });
        document.querySelectorAll("[data-close-profile-settings]").forEach((button) => {
            button.addEventListener("click", () => profileSettingsDialog.close());
        });
        if (profileSettingsDialog.dataset.showOnLoad === "true") {
            profileSettingsDialog.showModal();
        }
    }
})();