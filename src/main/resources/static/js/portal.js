'use strict';
const menu = document.querySelector('.nav-toggle');
menu?.addEventListener('click', () => {
    const open = menu.getAttribute('aria-expanded') !== 'true';
    menu.setAttribute('aria-expanded', String(open));
    document.body.classList.toggle('nav-open', open);
});
document.addEventListener('keydown', event => {
    if (event.key === 'Escape') {
        document.body.classList.remove('nav-open');
        menu?.setAttribute('aria-expanded', 'false');
    }
});
const dialog = document.querySelector('#confirm-dialog');
const approved = new WeakSet();
let pending = null;
document.addEventListener('submit', event => {
    const form = event.target;
    if (!(form instanceof HTMLFormElement) || !form.dataset.confirm) return;
    if (approved.delete(form)) return;
    event.preventDefault();
    if (!dialog?.showModal) {
        if (window.confirm(form.dataset.confirm)) {
            approved.add(form); form.requestSubmit(event.submitter || undefined);
        }
        return;
    }
    pending = {form, button: event.submitter};
    document.querySelector('#confirm-text').textContent = form.dataset.confirm;
    dialog.returnValue = 'cancel'; dialog.showModal();
});
dialog?.addEventListener('close', () => {
    const action = pending; pending = null;
    if (!action) return;
    if (dialog.returnValue === 'confirm') {
        approved.add(action.form); action.form.requestSubmit(action.button || undefined);
    } else action.button?.focus();
});
