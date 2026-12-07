// The P4 pages are embedded only in the local authenticated receptionist session.
(() => {
  const buttons = [...document.querySelectorAll('[data-reception-page]')];
  const frame = document.querySelector('#local-reception-frame');
  const workspace = document.querySelector('#workspace-view');
  const patients = document.querySelector('#nav-patients');
  let page = 'patients';
  function sendPage() {
    frame.contentWindow?.postMessage({type: 'g5:reception-page', page}, location.origin);
  }
  frame.addEventListener('load', sendPage);
  window.addEventListener('message', event => {
    if (event.origin !== location.origin || event.source !== frame.contentWindow ||
        event.data?.type !== 'g5:reception-patient' || state.user?.role !== 'RECEPTIONNISTE' ||
        typeof event.data.patientIns !== 'string') return;
    const context = {patientIns: event.data.patientIns,
      encounterId: typeof event.data.encounterId === 'string' ? event.data.encounterId : null,
      activeHospitalId: state.activeHospitalId, currentUserId: state.user.userId, currentUserRole: state.user.role};
    sessionStorage.setItem('g5.patientContext', JSON.stringify(context));
    window.dispatchEvent(new CustomEvent('g5:patient-context', {detail: context}));
  });
  buttons.forEach(button => button.addEventListener('click', () => {
    page = button.dataset.receptionPage;
    buttons.forEach(item => {
      const active = item === button;
      item.classList.toggle('active', active);
      if (active) item.setAttribute('aria-current', 'page'); else item.removeAttribute('aria-current');
    });
    if (!frame.getAttribute('src')) frame.src = '/local-reception/index.html';
    else sendPage();
    workspace.classList.add('hidden');
    frame.classList.remove('hidden');
  }));
  window.addEventListener('g5:session', event => {
    // The route exists only in the local Spring profile; OIDC retains the existing P1 interface.
    const localReception = event.detail?.role === 'RECEPTIONNISTE' && state.authMode === 'MOCK';
    buttons.forEach(button => button.classList.toggle('hidden', !localReception));
    patients.classList.toggle('hidden', localReception);
    if (localReception) buttons[0].click();
    else { frame.classList.add('hidden'); frame.removeAttribute('src'); }
  });
})();
