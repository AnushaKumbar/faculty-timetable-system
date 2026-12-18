const $ = (selector) => document.querySelector(selector);
const $$ = (selector) => [...document.querySelectorAll(selector)];
const WEEK_DAYS = ['Monday','Tuesday','Wednesday','Thursday','Friday','Saturday','Sunday'];

const state = {
  token: sessionStorage.getItem('ttToken') || '',
  user: null,
  terms: [],
  termId: '',
  years: [],
  yearStatuses: new Map(),
  masterStatus: null,
  masterValidation: null,
  page: 'dashboard',
  entries: [],
  yearConfig: null,
  gridOptions: null,
  assignmentOptions: null,
  gridView: 'DIVISION',
  facultyTimetable: null,
  hodOverview: null,
  lastValidation: null,
  selectedLoginRole: 'FACULTY',
  authChallengeId: null,
  authChallengeType: null,
  authOtpTimer: null,
};

class ApiError extends Error {
  constructor(message, status, code) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

async function api(path, options = {}) {
  const headers = { ...(state.token ? { Authorization: `Bearer ${state.token}` } : {}), ...(options.headers || {}) };
  if (options.body !== undefined) headers['Content-Type'] = 'application/json';
  const response = await fetch(path, { ...options, headers });
  const raw = response.status === 204 ? '' : await response.text();
  let body = null;
  if (raw) {
    try { body = JSON.parse(raw); } catch { body = null; }
  }
  if (!response.ok) {
    const message = body?.message || body?.error || `Request failed (${response.status}).`;
    if (response.status === 401 && state.token) {
      state.token = '';
      state.user = null;
      sessionStorage.removeItem('ttToken');
      showLoginView();
      showLoginError('Your session expired. Sign in again to continue.');
    }
    throw new ApiError(message, response.status, body?.code);
  }
  return body;
}

function showLoginError(message) {
  const alert = $('#loginAlert');
  alert.textContent = message;
  alert.hidden = false;
  alert.focus?.();
}

function hideLoginError() {
  $('#loginAlert').textContent = '';
  $('#loginAlert').hidden = true;
}

function showNotice(message, tone = 'success') {
  const alert = $('#globalAlert');
  alert.textContent = message;
  alert.classList.toggle('error', tone === 'error');
  alert.hidden = false;
}

function clearNotice() {
  $('#globalAlert').hidden = true;
  $('#globalAlert').textContent = '';
  $('#globalAlert').classList.remove('error');
}

function currentTerm() {
  return state.terms.find((term) => String(term.id) === String(state.termId));
}

function currentYear() {
  return Number($('#timetableYearSelect').value || state.years[0] || 1);
}

function isHod() {
  return state.user?.role === 'ADMIN_HOD';
}

function isFaculty() {
  return state.user?.role === 'FACULTY';
}

function isFirstYearCoordinator() {
  return state.user?.role === 'COORDINATOR' && state.user.coordinatorSubtype === 'FIRST_YEAR';
}

function isAllYearCoordinator() {
  return state.user?.role === 'COORDINATOR' && state.user.coordinatorSubtype === 'ALL_YEAR';
}

function roleName(user = state.user) {
  if (!user) return '';
  if (user.role === 'ADMIN_HOD') return 'Admin / HOD';
  if (user.role === 'FACULTY') return 'Faculty';
  if (user.coordinatorSubtype === 'FIRST_YEAR') return 'First-Year Coordinator';
  if (user.coordinatorSubtype === 'ALL_YEAR') return 'All-Year Coordinator';
  return user.role;
}

function allowedYears() {
  if (isHod()) return [1, 2, 3, 4];
  if (isFirstYearCoordinator()) return [1];
  if (isAllYearCoordinator()) return [2, 3, 4];
  return [];
}

function canEditCurrentYear() {
  if (isHod() || isFaculty()) return false;
  const status = state.yearStatuses.get(currentYear())?.status;
  return status !== 'REVALIDATION_REQUIRED';
}

function canCheckCurrentYear() {
  const year = currentYear();
  if (isHod()) return true;
  if (isFaculty() || !allowedYears().includes(year)) return false;
  return state.yearStatuses.get(year)?.status !== 'SUBMITTED';
}

function yearStatusMessage(status, year) {
  const prior = state.yearStatuses.get(year - 1);
  if (status?.error) return 'Status could not be loaded. Refresh to retry.';
  switch (status?.status) {
    case 'IN_PROGRESS': return 'Draft in progress · editable before submission';
    case 'SUBMITTED': return 'Submitted · coordinator edits reopen this year';
    case 'REOPENED': return 'Reopened · ready for correction';
    case 'REVALIDATION_REQUIRED': return 'Revalidation required before this year can proceed';
    case 'NOT_STARTED':
      if (year === 1) return 'Not generated yet';
      if (prior && prior.status !== 'SUBMITTED') return `Waiting for Year ${year - 1} to be submitted`;
      if (isFirstYearCoordinator()) return 'Not generated yet';
      return 'Not generated · earlier years must be submitted first';
    default: return status?.status || 'Status not available';
  }
}

function setStatusPill(element, value) {
  if (!element) return;
  const normalized = String(value || 'NOT_READY');
  const labels = {
    NOT_STARTED: 'Not generated', IN_PROGRESS: 'Draft in progress', SUBMITTED: 'Submitted',
    REOPENED: 'Reopened', REVALIDATION_REQUIRED: 'Needs revalidation', NOT_READY: 'Not ready',
    VALIDATION_FAILED: 'Validation failed', AWAITING_HOD_APPROVAL: 'Awaiting HOD approval',
    APPROVED: 'Approved', PUBLISHED: 'Published',
  };
  element.textContent = labels[normalized] || normalized.replaceAll('_', ' ').toLowerCase();
  element.className = 'status-pill';
  if (['SUBMITTED', 'APPROVED', 'PUBLISHED'].includes(normalized)) element.classList.add('good');
  if (['IN_PROGRESS', 'REOPENED', 'REVALIDATION_REQUIRED', 'AWAITING_HOD_APPROVAL'].includes(normalized)) element.classList.add('warning');
  if (['VALIDATION_FAILED'].includes(normalized)) element.classList.add('bad');
}

async function boot() {
  if (!state.token) {
    showLoginView();
    return;
  }
  try {
    const user = await api('/api/auth/me');
    state.user = user;
    $('#userLabel').textContent = user.username;
    $('#userAvatar').textContent = (user.username || 'U').slice(0, 1).toUpperCase();
    $('#roleLabel').textContent = roleName(user);
    $('#departmentLabel').textContent = 'Authorized department';
    await loadTerms();
    configureNavigation();
    $('#loginView').hidden = true;
    $('#appView').hidden = false;
    await refreshWorkspace();
    const preferredPage = 'dashboard';
    await setPage(preferredPage);
  } catch (error) {
    state.token = '';
    sessionStorage.removeItem('ttToken');
    state.user = null;
    showLoginView();
    showLoginError(error.message || 'Your session could not be verified. Please sign in again.');
  }
}

function showLoginView() {
  $('#loginView').hidden = false;
  $('#appView').hidden = true;
}

async function loadTerms() {
  state.terms = await api('/api/terms');
  const select = $('#termSelect');
  select.replaceChildren();
  if (!state.terms.length) {
    state.termId = '';
    showNotice('No academic term is configured for this department. Ask the Admin/HOD to configure one.', 'error');
    return;
  }
  for (const term of state.terms) {
    const option = document.createElement('option');
    option.value = term.id;
    option.textContent = `${term.termCode} · ${term.academicYear} · Semester ${term.semesterNo}`;
    select.append(option);
  }
  if (!state.terms.some((term) => String(term.id) === String(state.termId))) state.termId = String(state.terms[0].id);
  select.value = state.termId;
  const term = currentTerm();
  $('#termSummary').textContent = term ? `${term.academicYear} · Semester ${term.semesterNo}` : 'Select a term';
  $('#footerTerm').textContent = term ? `${term.termCode} · Semester ${term.semesterNo}` : 'No term selected';
}

function configureNavigation() {
  state.years = allowedYears();
  const items = isHod()
    ? [
        { id: 'dashboard', label: 'Overview', icon: '◫', group: 'WORKSPACE' },
        { id: 'timetable', label: 'Timetables', icon: '▦', group: 'WORKSPACE' },
        { id: 'allocations', label: 'Academic allocations', icon: '▤', group: 'CONFIGURATION' },
        { id: 'directory', label: 'Master data directory', icon: '▣', group: 'CONFIGURATION' },
        { id: 'calendar', label: 'Term calendar', icon: '◷', group: 'CONFIGURATION' },
        { id: 'resources', label: 'Resource reports', icon: '⌂', group: 'REPORTS' },
        { id: 'history', label: 'Timetable history & audit', icon: '◷', group: 'GOVERNANCE' },
        { id: 'faculty-approvals', label: 'Faculty account approvals', icon: '◎', group: 'GOVERNANCE' },
        { id: 'workflow', label: 'Review & publish', icon: '✓', group: 'GOVERNANCE' },
      ]
    : isFaculty()
      ? [
          { id: 'dashboard', label: 'Overview', icon: '◫', group: 'MY SCHEDULE' },
          { id: 'faculty', label: 'My timetable', icon: '▦', group: 'MY SCHEDULE' },
        ]
      : [
          { id: 'dashboard', label: 'Overview', icon: '◫', group: 'WORKSPACE' },
          { id: 'timetable', label: 'Year timetable', icon: '▦', group: 'WORKSPACE' },
          { id: 'resources', label: 'Resource reports', icon: '⌂', group: 'WORKSPACE' },
          { id: 'workflow', label: 'Workflow & validation', icon: '✓', group: 'WORKSPACE' },
        ];
  const nav = $('#sideNav');
  nav.replaceChildren();
  let lastGroup = '';
  for (const item of items) {
    if (item.group !== lastGroup) {
      const caption = document.createElement('div');
      caption.className = 'nav-caption';
      caption.textContent = item.group;
      nav.append(caption);
      lastGroup = item.group;
    }
    const link = document.createElement('a');
    link.href = `#${item.id}`;
    link.className = 'nav-item';
    link.dataset.pageLink = item.id;
    link.innerHTML = `<span class="nav-glyph" aria-hidden="true">${item.icon}</span><span>${item.label}</span>`;
    link.addEventListener('click', (event) => {
      event.preventDefault();
      setPage(item.id);
    });
    nav.append(link);
  }
  $('#unsupportedNote').hidden = isFaculty();
  $('#workflowOverview').hidden = isFaculty();
  $('#unsupportedNote').textContent = 'Department directories, term calendars, resource reports, faculty availability, HOD dashboard and timetable/audit history are available. CSV/Excel imports, report exports and version comparison are not included in this demo.';
}

async function refreshWorkspace() {
  if (!state.termId) {
    renderDashboard();
    return;
  }
  clearNotice();
  const years = allowedYears();
  state.yearStatuses = new Map();
  const statusResults = await Promise.all(years.map(async (year) => {
    try { return [year, await api(`/api/years/${year}/status?termId=${encodeURIComponent(state.termId)}`)]; }
    catch (error) { return [year, { error: error.message }]; }
  }));
  for (const [year, result] of statusResults) state.yearStatuses.set(year, result);
  if (statusResults.some(([, result]) => result.error)) {
    const failed = statusResults.filter(([, result]) => result.error).map(([year]) => `Year ${year}`).join(', ');
    showNotice(`Could not load status for ${failed}. Refresh to retry.`, 'error');
  }
  if (isHod() || isAllYearCoordinator()) {
    try { state.masterStatus = await api(`/api/master/terms/${state.termId}/status`); }
    catch (error) { state.masterStatus = null; showNotice(`Could not load combined timetable status: ${error.message}`, 'error'); }
  } else state.masterStatus = null;
  if (isHod()) { try { state.hodOverview = await api(`/api/hod/dashboard?termId=${encodeURIComponent(state.termId)}`); } catch (error) { state.hodOverview = null; showNotice(`Could not load department overview: ${error.message}`, 'error'); } }
  const term = currentTerm();
  $('#termSummary').textContent = term ? `${term.academicYear} · Semester ${term.semesterNo}` : 'Select a term';
  $('#footerTerm').textContent = term ? `${term.termCode} · Semester ${term.semesterNo}` : 'No term selected';
  renderDashboard();
  renderWorkflowRail();
  renderWorkflowPage();
}

function renderDashboard() {
  const term = currentTerm();
  const role = roleName();
  $('#welcomeEyebrow').textContent = isHod() ? 'ADMIN / HOD WORKSPACE' : isFaculty() ? 'FACULTY WORKSPACE' : 'COORDINATOR WORKSPACE';
  $('#welcomeTitle').textContent = `Welcome, ${state.user?.username || 'User'}`;
  $('#welcomeDescription').textContent = isFaculty()
    ? 'Your personal view of the published timetable and teaching load.'
    : isHod()
      ? 'Review the department schedule and move the term through approval and publication.'
      : 'Work through your permitted academic years using the latest HOD allocations.';
  const submitted = [...state.yearStatuses.values()].filter((item) => item.status === 'SUBMITTED').length;
  const statusesCount = state.yearStatuses.size;
  const cards = [
    { icon: '◷', label: 'ACTIVE TERM', value: term ? term.termCode : 'No term', detail: term ? `${term.academicYear} · Semester ${term.semesterNo}` : 'Ask the Admin/HOD to configure a term' },
    { icon: '◎', label: 'SIGNED IN AS', value: role, detail: state.user?.username || '' },
    { icon: '✓', label: 'YEARS SUBMITTED', value: isFaculty() ? 'Published view' : `${submitted} / ${statusesCount || allowedYears().length}`, detail: isHod() ? 'Across this department term' : isAllYearCoordinator() ? 'Years 2–4 in your scope' : isFirstYearCoordinator() ? 'Year 1 in your scope' : 'Your published timetable' },
    { icon: '▦', label: 'COMBINED STATUS', value: isFaculty() ? (state.facultyTimetable ? 'Loaded' : 'Not loaded') : (state.masterStatus?.status || (isFirstYearCoordinator() ? 'Year 1 workflow' : 'Unavailable')), detail: isFaculty() ? 'Personal timetable' : 'Validation and publication state' },
  ];
  if (isHod() && state.hodOverview) {
    const overview=state.hodOverview;
    cards.push(
      {icon:'♙',label:'ACTIVE FACULTY',value:overview.facultyCount,detail:'Department directory'},
      {icon:'▤',label:'ACTIVE SUBJECTS',value:overview.subjectCount,detail:'Across all four years'},
      {icon:'▦',label:'DIVISIONS',value:overview.divisionCount,detail:'Currently active'},
      {icon:'⌂',label:'ROOMS & LABS',value:`${overview.classroomCount} / ${overview.laboratoryCount}`,detail:'Classrooms / laboratories'},
      {icon:'✓',label:'ALLOCATIONS BY YEAR',value:overview.allocationsByYear.map(item=>`Y${item.yearNo}: ${item.allocationCount}`).join(' · ')||'None',detail:'Current approved allocations'},
    );
  }
  const container = $('#summaryCards'); container.replaceChildren();
  for (const item of cards) {
    const card = document.createElement('article'); card.className = 'summary-card';
    const icon = document.createElement('span'); icon.className = 'summary-icon'; icon.textContent = item.icon;
    const copy = document.createElement('div'); copy.className = 'summary-copy';
    const label = document.createElement('small'); label.textContent = item.label;
    const value = document.createElement('strong'); value.textContent = item.value;
    const detail = document.createElement('span'); detail.textContent = item.detail;
    copy.append(label, value, detail); card.append(icon, copy); container.append(card);
  }
  renderNextStep();
}

function renderWorkflowRail() {
  const rail = $('#workflowRail'); rail.replaceChildren();
  for (let year = 1; year <= 4; year++) {
    const status = state.yearStatuses.get(year);
    const isVisible = state.yearStatuses.has(year);
    const card = document.createElement('article'); card.className = 'year-node';
    if (status?.status === 'SUBMITTED') card.classList.add('complete');
    else if (status?.status === 'REOPENED' || status?.status === 'REVALIDATION_REQUIRED') card.classList.add('blocked');
    else if ((isFirstYearCoordinator() && year === 1) || (isAllYearCoordinator() && year === Number([...state.yearStatuses.keys()].find((n) => state.yearStatuses.get(n)?.status !== 'SUBMITTED'))) || (isHod() && year === Number([...state.yearStatuses.keys()].find((n) => state.yearStatuses.get(n)?.status !== 'SUBMITTED')))) card.classList.add('active');
    const number = document.createElement('span'); number.className = 'node-number'; number.textContent = String(year).padStart(2, '0');
    const copy = document.createElement('div'); copy.className = 'node-copy';
    const title = document.createElement('strong'); title.textContent = `Year ${year}`;
    const message = document.createElement('small');
    message.textContent = isVisible ? yearStatusMessage(status, year) : (isFaculty() ? 'Included in published faculty view' : 'Status managed by the First-Year Coordinator');
    const raw = document.createElement('small'); raw.className = 'status-text'; raw.textContent = isVisible ? (status.status || 'Unavailable').replaceAll('_', ' ') : 'Scope limited';
    copy.append(title, message, raw); card.append(number, copy); rail.append(card);
  }
  const master = document.createElement('article'); master.className = 'year-node';
  if (state.masterStatus?.status === 'PUBLISHED') master.classList.add('complete');
  else if (state.masterStatus?.status === 'AWAITING_HOD_APPROVAL' || state.masterStatus?.status === 'APPROVED') master.classList.add('active');
  const number = document.createElement('span'); number.className = 'node-number'; number.textContent = '05';
  const copy = document.createElement('div'); copy.className = 'node-copy';
  const title = document.createElement('strong'); title.textContent = 'Combined review';
  const message = document.createElement('small');
  message.textContent = state.masterStatus?.status ? state.masterStatus.status.replaceAll('_', ' ') : isFirstYearCoordinator() ? 'Available after sequential submissions' : 'Status not available';
  const raw = document.createElement('small'); raw.className = 'status-text'; raw.textContent = 'Validation → approval → publication';
  copy.append(title, message, raw); master.append(number, copy); rail.append(master);
}

function renderNextStep() {
  let title = 'Open timetable workspace';
  let description = 'Choose a year to review its current status and work with the timetable.';
  let target = isFaculty() ? 'faculty' : isHod() ? 'workflow' : 'timetable';
  let yearToOpen = state.years[0] || 1;
  if (isHod()) {
    if (state.masterStatus?.status === 'PUBLISHED') {
      title = 'Term timetable is published'; description = 'The current master timetable has completed the review and publication workflow.'; target = 'workflow';
    } else if (state.masterStatus?.status === 'AWAITING_HOD_APPROVAL' || state.masterStatus?.status === 'APPROVED') {
      title = 'Review the combined timetable'; description = 'Check the latest combined validation, then approve or publish when ready.'; target = 'workflow';
    } else {
      const pending = [...state.yearStatuses].find(([, value]) => value.status !== 'SUBMITTED');
      if (pending) { yearToOpen = pending[0]; title = `Review Year ${yearToOpen}`; description = `Current status: ${yearStatusMessage(pending[1], yearToOpen)}.`; target = 'timetable'; }
      else { title = 'Run combined validation'; description = 'All four years are submitted. Validate the combined timetable before approval.'; target = 'workflow'; }
    }
  } else if (isFirstYearCoordinator()) {
    const status = state.yearStatuses.get(1);
    title = status?.status === 'SUBMITTED' ? 'Year 1 is submitted' : 'Prepare Year 1';
    description = status?.status === 'SUBMITTED' ? 'Year 1 is submitted. A coordinator edit reopens it and flags later submitted years for revalidation.' : 'Generate from the latest HOD allocation, review the grid, validate and submit.';
    yearToOpen = 1;
  } else if (isAllYearCoordinator()) {
    const next = [2, 3, 4].find((year) => state.yearStatuses.get(year)?.status !== 'SUBMITTED');
    if (!next) {
      target = 'workflow';
      if (state.masterStatus?.status === 'PUBLISHED') {
        title = 'The master timetable is published';
        description = 'All four year schedules have completed the sequential review and publication workflow.';
      } else if (state.masterStatus?.status === 'AWAITING_HOD_APPROVAL' || state.masterStatus?.status === 'APPROVED') {
        title = 'Combined schedule sent for HOD review';
        description = 'The combined timetable is waiting for the Admin/HOD decision.';
      } else {
        title = 'Run combined validation';
        description = 'Years 2–4 are submitted. The backend will confirm that Year 1 is submitted before combined validation.';
      }
    } else {
      yearToOpen = next;
      const status = state.yearStatuses.get(next);
      title = status?.status === 'REVALIDATION_REQUIRED' ? `Revalidate Year ${next}` : `Continue with Year ${next}`;
      description = next === 2 && status?.status === 'NOT_STARTED'
        ? 'Year 2 generation depends on Year 1 submission. The backend checks this requirement when you generate.'
        : `${yearStatusMessage(status, next)}. Submit each year before moving to the next.`;
    }
  } else if (isFaculty()) {
    title = state.facultyTimetable ? 'Your timetable is ready' : 'Load your published timetable';
    description = state.facultyTimetable ? 'Review your published sessions and weekly workload.' : 'Your account can view its linked faculty timetable after publication.';
  }
  $('#nextStepTitle').textContent = title;
  $('#nextStepText').textContent = description;
  const button = $('#nextStepButton');
  button.hidden = false;
  button.textContent = isFaculty() ? 'Load my timetable →' : target === 'workflow' ? 'Open workflow →' : 'Open timetable →';
  button.onclick = async () => {
    if (target === 'timetable') {
      $('#timetableYearSelect').value = String(yearToOpen);
      await setPage('timetable');
    } else if (target === 'faculty') {
      await setPage('faculty'); await loadFacultyTimetable();
    } else await setPage(target);
  };
}

async function setPage(page) {
  const permitted = isHod() ? ['dashboard', 'timetable', 'allocations', 'directory', 'calendar', 'resources', 'history', 'faculty-approvals', 'workflow'] : isFaculty() ? ['dashboard', 'faculty'] : ['dashboard', 'timetable', 'resources', 'workflow'];
  if (!permitted.includes(page)) return;
  state.page = page;
  for (const section of $$('.page')) section.hidden = section.dataset.page !== page;
  for (const link of $$('.nav-item')) link.classList.toggle('active', link.dataset.pageLink === page);
  const labels = { dashboard: 'Overview', timetable: 'Timetables', resources: 'Resource reports', allocations: 'Academic allocations', directory: 'Master data directory', calendar: 'Term calendar', history: 'Timetable history & audit', 'faculty-approvals': 'Faculty account approvals', workflow: 'Review & validation', faculty: 'My timetable' };
  $('#pageCrumb').textContent = labels[page] || 'Workspace';
  closeMobileMenu();
  if (page === 'timetable') await loadYearWorkspace();
  if (page === 'resources') await loadResourceReport();
  if (page === 'allocations') await loadHodAllocations();
  if (page === 'directory') await loadHodDirectory();
  if (page === 'calendar') await loadHodCalendar();
  if (page === 'history') await loadHodHistory();
  if (page === 'faculty-approvals' && isHod()) await loadFacultyAccountApprovals();
  if (page === 'workflow') await renderWorkflowPage();
  if (page === 'faculty' && isFaculty()) { if (!state.facultyTimetable) await loadFacultyTimetable(); await loadFacultyAvailability(); }
}

function closeMobileMenu() {
  $('#sidebar').classList.remove('open');
  $('#mobileScrim').hidden = true;
  $('#menuButton').setAttribute('aria-expanded', 'false');
}

async function loadYearWorkspace() {
  if (!state.termId) return;
  const selectedYear = currentYear();
  $('#yearPickerWrap').hidden = isFirstYearCoordinator();
  const allowed = isHod() ? [1, 2, 3, 4] : allowedYears();
  $('#timetableYearSelect').replaceChildren(...allowed.map((y) => {
    const option = document.createElement('option'); option.value = y; option.textContent = `Year ${y}`; return option;
  }));
  $('#timetableYearSelect').value = String(allowed.includes(selectedYear) ? selectedYear : (allowed[0] || 1));
  const activeYear = currentYear();
  $('#timetableTitle').textContent = `Year ${activeYear} timetable`;
  $('#timetableDescription').textContent = isHod()
    ? 'Read-only schedule view. The year coordinator manages timetable slots.'
    : `Use the latest HOD allocation to generate and edit Year ${activeYear}. Editing a submitted year reopens it and flags later years for revalidation.`;
  setStatusPill($('#yearStatusPill'), state.yearStatuses.get(activeYear)?.status || 'NOT_STARTED');
  const validationButton = $('#validateYearButton');
  validationButton.hidden = !canCheckCurrentYear();
  validationButton.textContent = state.yearStatuses.get(activeYear)?.status === 'REVALIDATION_REQUIRED' ? 'Revalidate year' : 'Check validation';
  renderTimetableActions(activeYear);
  $('#gridLoading').hidden = false; $('#gridEmpty').hidden = true; $('#timetableGrid').replaceChildren();
  $('#coordinatorAllocationCard').hidden = true;
  $('#allocationVersionTag').hidden = true;
  try {
    const [config, entries, gridOptions] = await Promise.all([
      api(`/api/terms/${encodeURIComponent(state.termId)}/years/${activeYear}/config`),
      api(`/api/years/${activeYear}/entries?termId=${encodeURIComponent(state.termId)}`),
      api(`/api/years/${activeYear}/grid-options?termId=${encodeURIComponent(state.termId)}`),
    ]);
    state.yearConfig = config; state.entries = entries; state.gridOptions = gridOptions;
    updateGridResourceOptions();
    renderTimetableGrid(entries, config, activeYear);
    $('#gridEmpty').hidden = entries.length > 0;
    $('#entryCount').textContent = `${entries.length} ${entries.length === 1 ? 'session' : 'sessions'}`;
    if (!isHod()) await loadCoordinatorAllocation(activeYear);
  } catch (error) {
    state.entries = [];
    $('#gridEmpty').hidden = false;
    $('#gridEmpty').replaceChildren();
    const icon = document.createElement('span'); icon.className = 'empty-icon'; icon.textContent = '!';
    const title = document.createElement('strong'); title.textContent = 'Timetable could not be loaded';
    const message = document.createElement('span'); message.textContent = error.message;
    $('#gridEmpty').append(icon, title, message);
    showNotice(error.message, 'error');
  } finally { $('#gridLoading').hidden = true; }
  try {
    const status = await api(`/api/years/${activeYear}/status?termId=${encodeURIComponent(state.termId)}`);
    state.yearStatuses.set(activeYear, status); setStatusPill($('#yearStatusPill'), status.status); renderWorkflowRail(); renderDashboard();
  } catch (error) { showNotice(`Year status could not be refreshed: ${error.message}`, 'error'); }
}

function renderTimetableActions(year) {
  const actions = $('#timetableActions'); actions.replaceChildren();
  if (!isHod()) {
    const status = state.yearStatuses.get(year)?.status;
    if (status === 'SUBMITTED') {
      const note = document.createElement('span'); note.className = 'muted'; note.textContent = 'Editing a slot will reopen this year, flag later submitted years for revalidation and invalidate publication.'; actions.append(note); return;
    }
    if (status === 'REVALIDATION_REQUIRED') {
      const note = document.createElement('span'); note.className = 'muted'; note.textContent = 'This submitted year was affected by an earlier change. Revalidation must pass before editing or resubmission.'; actions.append(note); return;
    }
    addButton(actions, 'Generate timetable', 'primary', generateYear);
    addButton(actions, 'View HOD allocation', 'subtle', () => loadCoordinatorAllocation(year));
    addButton(actions, 'Submit year', 'dark', submitYear);
  } else {
    const note = document.createElement('span'); note.className = 'muted'; note.textContent = 'Clear active assignments for all four years in this term. Allocations and timetable history are retained.'; actions.append(note);
    addButton(actions, 'Clear all timetable assignments', 'danger', resetTermTimetables);
  }
}

function addButton(container, label, style, action) {
  const button = document.createElement('button'); button.type = 'button'; button.className = `button ${style}`; button.textContent = label;
  button.addEventListener('click', () => action(button)); container.append(button); return button;
}

async function loadCoordinatorAllocation(year) {
  try {
    const allocation = await api(`/api/years/${year}/allocations?termId=${encodeURIComponent(state.termId)}`);
    $('#coordinatorAllocationCard').hidden = false;
    $('#readAllocationVersion').textContent = `Version ${allocation.versionNo} · ${allocation.fingerprint.slice(0, 12)}`;
    const rows = $('#readAllocationRows'); rows.replaceChildren();
    for (const assignment of allocation.assignments) {
      const row = document.createElement('tr');
      for (const value of [assignment.divisionId, assignment.subjectId, assignment.weeklyHours]) { const cell = document.createElement('td'); cell.textContent = String(value); row.append(cell); }
      rows.append(row);
    }
    return allocation;
  } catch (error) {
    $('#coordinatorAllocationCard').hidden = false;
    $('#readAllocationVersion').textContent = 'Unavailable';
    const row = document.createElement('tr'); const cell = document.createElement('td'); cell.colSpan = 3;
    cell.textContent = `${error.message} Contact the Admin/HOD if the required allocation is missing.`; row.append(cell); $('#readAllocationRows').replaceChildren(row);
    showNotice(error.message, 'error');
    return null;
  }
}

function renderTimetableGrid(entries, config, year) {
  const grid = $('#timetableGrid'); grid.replaceChildren();
  const days = Number(config.workingDaysPerWeek); const periods = Number(config.periodsPerDay);
  grid.style.setProperty('--period-count', periods);
  grid.className = 'timetable-grid';
  const headerRow = document.createElement('div'); headerRow.className = 'grid-header-row';
  const corner = document.createElement('div'); corner.className = 'grid-head'; corner.textContent = 'Day / Period'; headerRow.append(corner);
  const periodHeadings = document.createElement('div'); periodHeadings.className = 'grid-periods grid-period-headings'; headerRow.append(periodHeadings);
  const periodTimes = new Map((config.periodTimes || []).map((item) => [Number(item.periodNo), item]));
  for (let period = 1; period <= periods; period++) {
    const cell = document.createElement('div'); cell.className = 'grid-head';
    const label = document.createElement('span'); label.textContent = `Period ${period}`; cell.append(label);
    const timing = periodTimes.get(period);
    if (timing) { const clock = document.createElement('small'); clock.className = 'period-clock'; clock.textContent = `${timing.startTime.slice(0, 5)}–${timing.endTime.slice(0, 5)}`; cell.append(clock); }
    periodHeadings.append(cell);
  }
  grid.append(headerRow);
  const view = $('#timetableViewSelect').value || 'DIVISION';
  const resourceId = Number($('#gridResourceSelect').value);
  const visibleEntries = view === 'ALL' ? entries : entries.filter((entry) =>
    view === 'DIVISION' ? entry.divisionId === resourceId :
      view === 'FACULTY' ? entry.facultyId === resourceId : entry.roomId === resourceId);
  const bySlot = new Map();
  visibleEntries.forEach((entry) => {
    const key = `${entry.dayNo}:${entry.periodNo}`;
    if (!bySlot.has(key)) bySlot.set(key, []);
    bySlot.get(key).push(entry);
  });
  const breaks = new Map((config.breaks || []).map((item) => [`${item.dayNo}:${item.periodNo}`, item.label]));
  // A lab is stored as one timetable entry per occupied period. Join those rows
  // for the grid so the user sees and edits the full lab as one scheduled block.
  const labBlocksByStart = new Map();
  const labSlotsCovered = new Set();
  if (view !== 'ALL') {
    for (const entry of visibleEntries) {
      if (entry.subjectType !== 'LAB' && entry.roomType !== 'LAB') continue;
      const length = Math.max(1, Number(entry.requiredConsecutivePeriods || 1));
      const blockStart = sessionBlockStart(entry);
      if (length < 2 || entry.periodNo !== blockStart || blockStart + length - 1 > periods) continue;
      const groupKey = `${entry.dayNo}:${entry.divisionId}:${entry.subjectId}:${entry.facultyId}:${entry.roomId}:${blockStart}`;
      if (labBlocksByStart.has(groupKey)) continue;
      const blockEntries = [];
      let complete = true;
      for (let offset = 0; offset < length; offset++) {
        if (breaks.has(`${entry.dayNo}:${blockStart + offset}`)) { complete = false; break; }
        const slotEntries = bySlot.get(`${entry.dayNo}:${blockStart + offset}`) || [];
        const matchingEntry = slotEntries.find((candidate) =>
          candidate.divisionId === entry.divisionId && candidate.subjectId === entry.subjectId &&
          candidate.facultyId === entry.facultyId && candidate.roomId === entry.roomId &&
          Number(candidate.requiredConsecutivePeriods || 1) === length &&
          (candidate.subjectType === 'LAB' || candidate.roomType === 'LAB'));
        if (!matchingEntry) { complete = false; break; }
        blockEntries.push(matchingEntry);
      }
      if (!complete) continue;
      labBlocksByStart.set(groupKey, blockEntries);
      for (let offset = 1; offset < length; offset++) labSlotsCovered.add(`${entry.dayNo}:${blockStart + offset}`);
    }
  }
  for (let day = 1; day <= days; day++) {
    const dayRow = document.createElement('div'); dayRow.className = 'grid-day-row';
    const dayCell = document.createElement('div'); dayCell.className = 'grid-day';
    const dayName = document.createElement('strong'); dayName.textContent = WEEK_DAYS[day - 1] || `Day ${day}`;
    const periodsUsed = new Set(visibleEntries.filter((entry) => entry.dayNo === day).map((entry) => entry.periodNo)).size;
    const dayLoad = document.createElement('small'); dayLoad.textContent = `${periodsUsed} / ${periods} periods`;
    dayCell.append(dayName, dayLoad); dayRow.append(dayCell);
    const periodCells = document.createElement('div'); periodCells.className = 'grid-periods'; dayRow.append(periodCells);
    for (let period = 1; period <= periods; period++) {
      if (labSlotsCovered.has(`${day}:${period}`)) continue;
      const cell = document.createElement('div'); cell.className = 'grid-cell';
      const key = `${day}:${period}`;
      const assigned = bySlot.get(key) || [];
      const blockGroups = [...labBlocksByStart.entries()].filter(([groupKey]) => groupKey.startsWith(`${day}:`) && groupKey.endsWith(`:${period}`));
      if (breaks.has(key)) {
        cell.classList.add('break-cell');
        const label = document.createElement('span'); label.className = 'break-label'; label.textContent = breaks.get(key); cell.append(label);
      } else if (!assigned.length) {
        const editable = canEditCurrentYear();
        const empty = document.createElement(editable ? 'button' : 'div');
        empty.className = `empty-slot${editable ? '' : ' empty-slot-readonly'}`;
        if (editable) { empty.type = 'button'; empty.textContent = '+ Assign Slot'; empty.addEventListener('click', () => openSlotAssignment(day, period)); }
        else empty.textContent = 'Free period';
        cell.append(empty);
      } else {
        if (blockGroups.length) {
          const blockEntries = blockGroups.flatMap(([, entries]) => entries.slice(0, 1));
          const blockLength = Number(blockEntries[0]?.requiredConsecutivePeriods || 1);
          cell.classList.add('lab-grid-block');
          cell.style.gridColumn = `span ${blockLength}`;
          cell.style.setProperty('--lab-period-count', blockLength);
          for (const entry of blockEntries) cell.append(createSlotCard(entry, year, () => openSlotAssignment(day, period, entry), blockLength));
        } else {
          for (const entry of assigned) cell.append(createSlotCard(entry, year, () => openSlotAssignment(day, period, entry)));
        }
      }
      periodCells.append(cell);
    }
    grid.append(dayRow);
  }
}

function updateGridResourceOptions() {
  const view = $('#timetableViewSelect').value || state.gridView || 'DIVISION';
  state.gridView = view;
  const picker = $('#gridResourcePicker');
  const select = $('#gridResourceSelect');
  const kind = view === 'FACULTY' ? 'faculty' : view === 'ROOM' ? 'rooms' : 'divisions';
  const options = state.gridOptions?.[kind] || [];
  picker.hidden = view === 'ALL';
  picker.firstChild.textContent = view === 'FACULTY' ? 'Faculty' : view === 'ROOM' ? 'Room / lab' : 'Division';
  const selected = select.value;
  select.replaceChildren(...options.map((item) => {
    const option = document.createElement('option'); option.value = item.id; option.textContent = `${item.code} · ${item.name}`; return option;
  }));
  if (options.some((item) => String(item.id) === selected)) select.value = selected;
  if (state.yearConfig) renderTimetableGrid(state.entries, state.yearConfig, currentYear());
}

async function openSlotAssignment(day, period, entry = null) {
  try {
    const options=await api(`/api/years/${currentYear()}/assignment-options?termId=${encodeURIComponent(state.termId)}&dayNo=${day}&periodNo=${period}&excludeEntryId=${entry?.id || 0}`);
    const form=$('#slotAssignForm'); state.assignmentOptions=options; form.elements.entryId.value=entry ? String(entry.id) : '';
    const populate=(name,items,labelFn)=>{const select=form.elements[name];select.replaceChildren(...items.map(item=>{const option=document.createElement('option');option.value=item.id;option.textContent=labelFn(item);return option;}));};
    populate('divisionId',options.divisions,item=>item.label);
    populate('dayNo',Array.from({length:Number(state.yearConfig.workingDaysPerWeek)},(_,i)=>({id:i+1,label:WEEK_DAYS[i]||`Day ${i+1}`})),item=>item.label);
    populate('periodNo',Array.from({length:Number(state.yearConfig.periodsPerDay)},(_,i)=>({id:i+1,label:`Period ${i+1}`})),item=>item.label);
    if (entry) form.elements.divisionId.value=String(entry.divisionId);
    else if ($('#timetableViewSelect').value==='DIVISION' && $('#gridResourceSelect').value) form.elements.divisionId.value=$('#gridResourceSelect').value;
    refreshAssignmentChoices();
    if (entry) {
      form.elements.subjectId.value=String(entry.subjectId); refreshAssignmentChoices();
      form.elements.facultyId.value=String(entry.facultyId); form.elements.roomId.value=String(entry.roomId);
      form.elements.consecutivePeriods.value=String(entry.requiredConsecutivePeriods || 1);
    }
    const selectedDay=entry ? entry.dayNo : day;
    const selectedPeriod=entry ? sessionBlockStart(entry) : period;
    form.elements.dayNo.value=String(selectedDay); form.elements.periodNo.value=String(selectedPeriod);
    form.elements.entryId.value=entry ? String(entry.id) : '';
    $('#slotAssignTitle').textContent=entry ? 'Edit timetable assignment' : 'Assign timetable slot';
    $('#saveSlotAssignment').textContent=entry ? 'Save changes' : 'Save assignment';
    $('#clearSlotAssignment').hidden=!entry;
    $('#slotAssignContext').textContent=`Year ${currentYear()} · ${WEEK_DAYS[selectedDay-1] || `Day ${selectedDay}`} · Period ${selectedPeriod}${entry ? ` · ${entry.divisionCode}` : ''}`;
    $('#slotAssignDialog').showModal();
  } catch(error) { showNotice(error.message,'error'); }
}

function sessionBlockStart(entry) {
  const blockLength=Math.max(1,Number(entry.requiredConsecutivePeriods||1));
  const sameBlock = (periodNo) => state.entries.some(item =>
    item.divisionId===entry.divisionId && item.subjectId===entry.subjectId && item.dayNo===entry.dayNo &&
    item.periodNo===periodNo && Number(item.requiredConsecutivePeriods||1)===blockLength);
  let start=entry.periodNo;
  while(start>1 && entry.periodNo-start<blockLength-1 && sameBlock(start-1)) start--;
  return start;
}

async function refreshAssignmentAvailability() {
  const form=$('#slotAssignForm');
  const facultyId=form.elements.facultyId.value, roomId=form.elements.roomId.value;
  const day=Number(form.elements.dayNo.value), period=Number(form.elements.periodNo.value), entryId=form.elements.entryId.value||0;
  try {
    state.assignmentOptions=await api(`/api/years/${currentYear()}/assignment-options?termId=${encodeURIComponent(state.termId)}&dayNo=${day}&periodNo=${period}&excludeEntryId=${entryId}`);
    refreshAssignmentChoices(false);
    if([...form.elements.facultyId.options].some(option=>option.value===facultyId))form.elements.facultyId.value=facultyId;
    if([...form.elements.roomId.options].some(option=>option.value===roomId))form.elements.roomId.value=roomId;
  } catch(error) { showNotice(error.message,'error'); }
}

function refreshAssignmentChoices(resetConsecutive = true) {
  const form=$('#slotAssignForm'), options=state.assignmentOptions;
  if(!options) return;
  const selectedValues=Object.fromEntries(['subjectId','facultyId','roomId'].map(name=>[name,form.elements[name].value]));
  const setOptions=(name,items,labelFn,emptyText)=>{
    const select=form.elements[name];
    select.replaceChildren();
    if(!items.length){
      const placeholder=document.createElement('option');
      placeholder.value=''; placeholder.textContent=emptyText; placeholder.disabled=true; placeholder.selected=true;
      select.append(placeholder);
      return;
    }
    select.replaceChildren(...items.map(item=>{const option=document.createElement('option');option.value=item.id;option.textContent=labelFn(item);return option;}));
  };
  const divisionId=Number(form.elements.divisionId.value);
  const eligibleSubjectIds=new Set(options.allocations.filter(pair=>Number(pair.divisionId)===divisionId).map(pair=>Number(pair.subjectId)));
  const subjects=options.subjects.filter(subject=>eligibleSubjectIds.has(Number(subject.id)));
  const selectedSubject=Number(selectedValues.subjectId);
  setOptions('subjectId',subjects,item=>`${item.code} · ${item.name} (${item.type})`,'No approved subjects allocated to this division');
  const subjectId=subjects.some(item=>Number(item.id)===selectedSubject)?selectedSubject:Number(subjects[0]?.id || 0);
  form.elements.subjectId.value=subjectId ? String(subjectId) : '';
  const subject=subjects.find(item=>Number(item.id)===subjectId);
  form.elements.sessionType.value=subject ? subject.type : '';
  const blockLength=form.elements.consecutivePeriods;
  const selectedLength=Number(blockLength.value || 1);
  const allowedLengths=subject?.type==='LAB'?[2,3]:subject?[1]:[];
  blockLength.replaceChildren(...allowedLengths.map(length=>{
    const option=document.createElement('option'); option.value=String(length);
      option.textContent=length===1?'1 period':`${length}-period lab block`;
    return option;
  }));
  if(subject&&resetConsecutive)blockLength.value=String(subject.requiredConsecutivePeriods||3);
  else if(allowedLengths.includes(selectedLength))blockLength.value=String(selectedLength);
  else if(allowedLengths.length)blockLength.value=String(allowedLengths.at(-1));
  blockLength.disabled=!subject;
  const eligibleFacultyIds=new Set(options.eligibility.filter(pair=>Number(pair.subjectId)===subjectId).map(pair=>Number(pair.facultyId)));
  const faculty=options.faculty.filter(item=>eligibleFacultyIds.has(Number(item.id)));
  const rooms=options.rooms.filter(item=>subject && item.type===subject.requiredRoomType);
  setOptions('facultyId',faculty,item=>`${item.code} · ${item.name} · ${item.assignedPeriods}/${item.maxWeeklyHours} periods${item.unavailable ? ' · unavailable' : ''}`,'No eligible faculty configured for this subject');
  setOptions('roomId',rooms,item=>`${item.code} · ${item.type}${item.occupiedBy ? ` · occupied: ${item.occupiedBy}` : ' · available'}`,subject?`No active ${subject.requiredRoomType.toLowerCase()} rooms are configured`:'Choose a subject first');
  for (const name of ['facultyId','roomId']) {
    const select=form.elements[name];
    if ([...select.options].some(option=>option.value===selectedValues[name])) select.value=selectedValues[name];
  }
  const division=options.divisions.find(item=>Number(item.id)===divisionId);
  const message=$('#assignmentOptionsMessage');
  message.textContent=!division
    ? `No active divisions are configured for Year ${currentYear()}. Add or activate a division before assigning slots.`
    : !subjects.length
      ? `No approved subjects are allocated to ${division.label}. Update and approve Year ${currentYear()} in Academic allocations before assigning timetable slots.`
      : subject&&!faculty.length
        ? `No active faculty member is eligible to teach ${subject.code}. Configure faculty eligibility before assigning this slot.`
        : subject&&!rooms.length
          ? `No active ${subject.requiredRoomType.toLowerCase()} rooms are available for ${subject.code}. Add or activate a matching room.`
          : '';
  message.hidden=!message.textContent;
}

async function saveSlotAssignment(event) {
  event.preventDefault(); const form=event.currentTarget;
  // Rebuild dependent fields at submit time so a stale dialog can never send a
  // theory subject with lab duration (or a room/faculty from another subject).
  refreshAssignmentChoices(false);
  const options=state.assignmentOptions;
  const divisionId=Number(form.elements.divisionId.value), subjectId=Number(form.elements.subjectId.value);
  const subject=options?.subjects.find(item=>Number(item.id)===subjectId
    && options.allocations.some(pair=>Number(pair.divisionId)===divisionId&&Number(pair.subjectId)===subjectId));
  const duration=Number(form.elements.consecutivePeriods.value);
  const durationAllowed=subject && (subject.type==='LAB' ? [2,3].includes(duration) : duration===1);
  if (!subject || !durationAllowed) {
    showNotice('Choose an allocated subject and a session length that matches its type, then save again.','error');
    return;
  }
  if (!form.elements.facultyId.value || !form.elements.roomId.value) {
    showNotice('Choose an eligible faculty member and a matching room or laboratory before saving.','error');
    return;
  }
  const payload=Object.fromEntries(new FormData(form));
  const entryId=payload.entryId;
  for(const key of ['divisionId','subjectId','facultyId','roomId','dayNo','periodNo']) payload[key]=Number(payload[key]);
  delete payload.entryId; delete payload.sessionType;
  payload.consecutivePeriods=Number(payload.consecutivePeriods);
  try { await api(`/api/years/${currentYear()}/entries${entryId ? `/${entryId}` : ''}?termId=${encodeURIComponent(state.termId)}`,{method:entryId?'PUT':'POST',body:JSON.stringify(payload)}); $('#slotAssignDialog').close(); showNotice(entryId ? 'Assignment updated after E3 validation.' : 'Slot assigned after E3 validation.'); await loadYearWorkspace(); }
  catch(error) { showNotice(error.message,'error'); }
}

async function clearSlotAssignment() {
  const entryId=$('#slotAssignForm').elements.entryId.value;
  if(!entryId)return;
  try { await api(`/api/years/${currentYear()}/entries/${entryId}?termId=${encodeURIComponent(state.termId)}`,{method:'DELETE'}); $('#slotAssignDialog').close(); showNotice('Assignment cleared. Validate the draft before submission.'); await loadYearWorkspace(); }
  catch(error) { showNotice(error.message,'error'); }
}

function createSlotCard(entry, year, onEdit, blockLength = 1) {
  const card = document.createElement('article'); card.className = `slot-card${entry.subjectType === 'LAB' || entry.roomType === 'LAB' ? ' lab' : ''}`;
  const subjectInfo=state.gridOptions?.subjects?.find(item=>item.id===entry.subjectId);
  const facultyInfo=state.gridOptions?.faculty?.find(item=>item.id===entry.facultyId);
  const heading = document.createElement('div'); heading.className = 'slot-card-heading';
  const code = document.createElement('span'); code.className = 'slot-code'; code.textContent = entry.subjectCode;
  const kind = document.createElement('span'); kind.className = 'slot-kind'; kind.textContent = entry.subjectType === 'LAB' ? 'Laboratory' : 'Theory';
  heading.append(code, kind);
  const subject = document.createElement('strong'); subject.className = 'slot-subject-name'; subject.textContent = subjectInfo?.name || entry.subjectCode;
  const details = document.createElement('div'); details.className = 'slot-card-details';
  const faculty = document.createElement('span'); faculty.textContent = facultyInfo?.name || entry.facultyCode;
  const room = document.createElement('small'); room.textContent = entry.roomCode;
  details.append(faculty, room);
  const footer = document.createElement('div'); footer.className = 'slot-card-footer';
  if ($('#timetableViewSelect').value !== 'DIVISION') { const division = document.createElement('span'); division.textContent = `Division ${entry.divisionCode}`; footer.append(division); }
  const meta = document.createElement('small'); meta.textContent = blockLength > 1
    ? `P${entry.periodNo}–P${entry.periodNo + blockLength - 1} · ${blockLength}-period block`
    : `Year ${year} · P${entry.periodNo}`;
  footer.append(meta);
  card.append(heading, subject, details, footer);
  if (canEditCurrentYear()) {
    card.tabIndex = 0; card.setAttribute('role', 'button');
    card.setAttribute('aria-label', `${entry.subjectCode}, Division ${entry.divisionCode}, Period ${entry.periodNo}; edit assignment`);
    card.addEventListener('click', onEdit);
    card.addEventListener('keydown', (event) => { if (event.key === 'Enter' || event.key === ' ') { event.preventDefault(); onEdit(); } });
  }
  return card;
}

async function openSlotEditor(entry, card, config) {
  try {
    const options=await api(`/api/years/${currentYear()}/assignment-options?termId=${encodeURIComponent(state.termId)}`);
    const editor=document.createElement('div'); editor.className='edit-controls';
    const makeSelect=(label,items,id,labelFn)=>{const select=document.createElement('select');select.setAttribute('aria-label',label);for(const item of items){const option=document.createElement('option');option.value=item.id;option.textContent=labelFn(item);select.append(option);}select.value=String(id);return select;};
    const division=makeSelect('Division',options.divisions,entry.divisionId,item=>item.label);
    const subjectChoices=()=>options.subjects.filter(item=>options.allocations.some(pair=>pair.divisionId===Number(division.value)&&pair.subjectId===item.id));
    const subject=makeSelect('Subject',subjectChoices(),entry.subjectId,item=>`${item.code} · ${item.name}`);
    const facultyChoices=()=>{const eligible=new Set(options.eligibility.filter(pair=>pair.subjectId===Number(subject.value)).map(pair=>pair.facultyId));return options.faculty.filter(item=>eligible.has(item.id));};
    const faculty=makeSelect('Faculty',facultyChoices(),entry.facultyId,item=>`${item.code} · ${item.name}`);
    const roomChoices=()=>options.rooms.filter(item=>item.type===options.subjects.find(s=>s.id===Number(subject.value))?.requiredRoomType);
    const room=makeSelect('Room',roomChoices(),entry.roomId,item=>`${item.code} · ${item.type}`);
    division.addEventListener('change',()=>{const choices=subjectChoices();subject.replaceChildren(...choices.map(item=>{const o=document.createElement('option');o.value=item.id;o.textContent=`${item.code} · ${item.name}`;return o;}));subject.dispatchEvent(new Event('change'));});
    subject.addEventListener('change',()=>{const fc=facultyChoices(),rc=roomChoices();faculty.replaceChildren(...fc.map(item=>{const o=document.createElement('option');o.value=item.id;o.textContent=`${item.code} · ${item.name}`;return o;}));room.replaceChildren(...rc.map(item=>{const o=document.createElement('option');o.value=item.id;o.textContent=`${item.code} · ${item.type}`;return o;}));});
    const day=makeSelect('Day',Array.from({length:Number(config.workingDaysPerWeek)},(_,i)=>({id:i+1,label:`Day ${i+1}`})),entry.dayNo,item=>item.label);
    const period=makeSelect('Period',Array.from({length:Number(config.periodsPerDay)},(_,i)=>({id:i+1,label:`Period ${i+1}`})),entry.periodNo,item=>item.label);
    const save=document.createElement('button');save.type='button';save.className='save-edit';save.textContent='Save';
    const cancel=document.createElement('button');cancel.type='button';cancel.className='cancel-edit';cancel.textContent='Cancel';
    save.addEventListener('click',async()=>{save.disabled=true;try{await api(`/api/years/${currentYear()}/entries/${entry.id}?termId=${encodeURIComponent(state.termId)}`,{method:'PUT',body:JSON.stringify({divisionId:Number(division.value),subjectId:Number(subject.value),facultyId:Number(faculty.value),roomId:Number(room.value),dayNo:Number(day.value),periodNo:Number(period.value)})});showNotice('Timetable entry updated after backend validation.');await loadYearWorkspace();}catch(error){save.disabled=false;showNotice(error.message,'error');}});
    cancel.addEventListener('click',()=>{if(state.yearConfig)card.replaceWith(createSlotCard(entry,currentYear(),state.yearConfig));});
    editor.append(division,subject,faculty,room,day,period,save,cancel);card.querySelector('.slot-edit')?.remove();card.append(editor);
  } catch(error){showNotice(error.message,'error');}
}

function renderValidation(result, container) {
  container.replaceChildren(); container.classList.remove('empty-result');
  const summary = document.createElement('div'); summary.className = `validation-summary ${result.valid ? 'valid' : 'invalid'}`;
  const mark = document.createElement('span'); mark.className = 'validation-mark'; mark.textContent = result.valid ? '✓' : '!';
  const text = document.createElement('span'); text.textContent = result.valid ? 'All hard constraints passed.' : `${result.violations?.length || 0} validation issue(s) need attention.`;
  const checked = document.createElement('small'); checked.className = 'muted'; checked.textContent = result.checkedAt ? `Checked ${new Date(result.checkedAt).toLocaleString()}` : '';
  summary.append(mark, text, checked); container.append(summary);
  if (!result.valid && result.violations?.length) {
    const list = document.createElement('div'); list.className = 'violation-list';
    for (const issue of result.violations) { const row = document.createElement('div'); row.className = 'violation-item'; row.textContent = issue.message || issue.rule; list.append(row); }
    container.append(list);
  }
}

function renderGeneration(result) {
  const summary = $('#generationSummary'); summary.hidden = false; summary.replaceChildren();
  const facts = [
    ['Outcome', result.outcome], ['Allocation version', result.allocationVersionId],
    ['Sessions', result.entries?.length || 0], ['Elapsed', `${result.elapsedMillis} ms`],
    ['Relaxation tier', result.relaxationTier], ['Search nodes', result.nodesExplored],
  ];
  for (const [label, value] of facts) {
    const chip = document.createElement('span'); chip.className = 'metric-chip';
    const strong = document.createElement('strong'); strong.textContent = `${label}: `;
    chip.append(strong, document.createTextNode(String(value))); summary.append(chip);
  }
  if (result.relaxations?.length) { const chip = document.createElement('span'); chip.className = 'metric-chip'; chip.textContent = `Relaxations: ${result.relaxations.join(', ')}`; summary.append(chip); }
  if (result.blockingConstraints?.length) { const chip = document.createElement('span'); chip.className = 'metric-chip'; chip.textContent = `Blocked by: ${result.blockingConstraints.join(', ')}`; summary.append(chip); }
}

async function generateYear(button) {
  const year = currentYear();
  if (!window.confirm(`Generate Year ${year} using the latest HOD allocation and earlier submitted years?`)) return;
  await withBusy(button, async () => {
    $('#generationSummary').hidden = true;
    const response = await api(`/api/years/${year}/generate?termId=${encodeURIComponent(state.termId)}`, { method: 'POST' });
    renderGeneration(response.result);
    if (response.result.outcome !== 'FEASIBLE') {
      showNotice(`Generation ${response.result.outcome.toLowerCase()}: ${response.result.blockingConstraints?.join('; ') || 'No feasible schedule was returned.'}`, 'error');
      return;
    }
    showNotice(`Year ${year} generated from allocation version ${response.result.allocationVersionId}.`);
    await refreshWorkspace(); await loadYearWorkspace();
  });
}

async function validateYear(button) {
  const year = currentYear();
  await withBusy(button, async () => {
    const result = await api(`/api/years/${year}/validate?termId=${encodeURIComponent(state.termId)}`, { method: 'POST' });
    state.lastValidation = result; renderValidation(result, $('#yearValidation'));
    showNotice(result.valid ? `Year ${year} passed validation.` : `Year ${year} has validation issues. Review the details below.`, result.valid ? 'success' : 'error');
    await refreshWorkspace(); await loadYearWorkspace();
  });
}

async function submitYear(button) {
  const year = currentYear();
  await withBusy(button, async () => {
    const validation = await api(`/api/years/${year}/validate?termId=${encodeURIComponent(state.termId)}`, { method: 'POST' });
    state.lastValidation = validation; renderValidation(validation, $('#yearValidation'));
    if (!validation.valid) {
      const issueCount = validation.violations?.length || 0;
      showNotice(`Year ${year} was not submitted: fix the ${issueCount} validation issue${issueCount === 1 ? '' : 's'} shown below, then try again.`, 'error');
      $('#yearValidation').scrollIntoView({ behavior: 'smooth', block: 'center' });
      return;
    }
    if (!window.confirm(`Submit Year ${year}? A later coordinator edit will reopen it, flag later years for revalidation and invalidate publication.`)) return;
    const result = await api(`/api/years/${year}/submit?termId=${encodeURIComponent(state.termId)}`, { method: 'POST' });
    showNotice(`Year ${year} is ${result.status}.`);
    await refreshWorkspace(); await loadYearWorkspace();
  });
}

async function withBusy(button, action) {
  if (!button) return;
  const label = button.textContent; button.disabled = true; button.setAttribute('aria-busy', 'true'); button.textContent = 'Working…';
  try { await action(); }
  catch (error) { showNotice(error.message, 'error'); }
  finally { button.disabled = false; button.removeAttribute('aria-busy'); button.textContent = label; }
}

async function loadHodAllocations() {
  if (!isHod() || !state.termId) return;
  const year = Number($('#hodYearSelect').value || 1);
  const tbody = $('#hodAllocationRows'); tbody.replaceChildren();
  $('#hodAllocationVersion').textContent = 'Loading allocation…';
  try {
    const [allDivisions,allSubjects]=await Promise.all([api('/api/hod/directory/divisions'),api('/api/hod/directory/subjects')]);
    const divisions=allDivisions.filter(item=>item.active&&item.yearNo===year), subjects=allSubjects.filter(item=>item.active&&item.yearNo===year);
    const form=$('#addAllocationForm');
    const fill=(select,items,label)=>select.replaceChildren(...items.map(item=>{const option=document.createElement('option');option.value=item.id;option.textContent=label(item);return option;}));
    fill(form.elements.divisionId,divisions,item=>`${item.divisionCode} · ${item.strength} students`);
    fill(form.elements.subjectId,subjects,item=>`${item.subjectCode} · ${item.name} (${item.subjectType})`);
    const allocation = await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/years/${year}/allocations`);
    $('#hodAllocationVersion').textContent = `Version ${allocation.versionNo} · fingerprint ${allocation.fingerprint.slice(0, 12)}`;
    for (const assignment of allocation.assignments) {
      const row = document.createElement('tr');
      const division = document.createElement('td'); const divisionRecord=divisions.find(item=>item.id===assignment.divisionId); division.textContent = divisionRecord?.divisionCode || `ID ${assignment.divisionId}`;
      const subject = document.createElement('td'); const subjectRecord=subjects.find(item=>item.id===assignment.subjectId); subject.textContent = subjectRecord ? `${subjectRecord.subjectCode} · ${subjectRecord.name}` : `ID ${assignment.subjectId}`;
      const hoursCell = document.createElement('td'); const hours = document.createElement('input'); hours.type = 'number'; hours.min = '1'; hours.max = '100'; hours.value = assignment.weeklyHours; hours.setAttribute('aria-label', `Required weekly hours for division ${assignment.divisionId}, subject ${assignment.subjectId}`); hoursCell.append(hours);
      const actions = document.createElement('td');
      const save = document.createElement('button'); save.type = 'button'; save.className = 'button subtle table-action'; save.textContent = 'Save';
      save.addEventListener('click', () => withBusy(save, async () => {
        await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/years/${year}/allocations/${assignment.divisionId}/${assignment.subjectId}`, { method: 'PUT', body: JSON.stringify({ weeklyHours: Number(hours.value) }) });
        showNotice('Weekly hours saved as a new current approved allocation version.'); await loadHodAllocations(); await refreshWorkspace();
      }));
      const remove = document.createElement('button'); remove.type = 'button'; remove.className = 'button danger table-action'; remove.textContent = 'Remove';
      remove.addEventListener('click', () => {
        if (!window.confirm(`Remove the allocation for division ${assignment.divisionId}, subject ${assignment.subjectId}?`)) return;
        withBusy(remove, async () => { await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/years/${year}/allocations/${assignment.divisionId}/${assignment.subjectId}`, { method: 'DELETE' }); showNotice('Allocation removed in a new approved version.'); await loadHodAllocations(); await refreshWorkspace(); });
      });
      actions.append(save, remove); row.append(division, subject, hoursCell, actions); tbody.append(row);
    }
    if (!allocation.assignments.length) tbody.innerHTML = '<tr><td colspan="4">No assignments in this approved version.</td></tr>';
    if (!divisions.length || !subjects.length) { form.querySelector('button[type="submit"]').disabled=true; showNotice(`Add active divisions and subjects for Year ${year} before making allocations.`, 'error'); }
    else form.querySelector('button[type="submit"]').disabled=false;
  } catch (error) {
    $('#hodAllocationVersion').textContent = 'No current allocation';
    const row = document.createElement('tr'); const cell = document.createElement('td'); cell.colSpan = 4; cell.textContent = error.message; row.append(cell); tbody.append(row);
    if (error.status !== 404) showNotice(error.message, 'error');
  }
}

async function loadHodDirectory() {
  const host = $('#directoryTables');
  host.classList.add('directory-table-list');
  host.replaceChildren();
  const collections = [
    ['Faculty', 'faculty', ['facultyCode', 'displayName', 'email', 'phone', 'designation', 'specialization', 'active']],
    ['Subjects', 'subjects', ['subjectCode', 'name', 'shortName', 'yearNo', 'subjectType', 'requiredConsecutivePeriods', 'requiredRoomType', 'active']],
    ['Divisions', 'divisions', ['yearNo', 'divisionCode', 'strength', 'active']],
    ['Rooms and labs', 'rooms', ['roomCode', 'name', 'roomType', 'capacity', 'building', 'equipment', 'active']],
  ];
  try {
    const results = await Promise.all([
      ...collections.map(([, path]) => api(`/api/hod/directory/${path}`)),
      api('/api/hod/directory/eligibility'),
    ]);
    for (let index = 0; index < collections.length; index++) {
      const [title, , fields] = collections[index];
      const rows = results[index];
      const section = document.createElement('section'); section.className = 'surface directory-card';
      const headingRow=document.createElement('div');headingRow.className='directory-card-heading';
      const headingGroup=document.createElement('div');headingGroup.className='directory-title-group';
      const eyebrow=document.createElement('p');eyebrow.className='eyebrow';eyebrow.textContent='DEPARTMENT RECORDS';
      const heading = document.createElement('h2'); heading.textContent = title;
      const count=document.createElement('span');count.className='directory-count';count.textContent=String(rows.length);count.setAttribute('aria-label',`${rows.length} records`);
      headingGroup.append(eyebrow,heading);headingRow.append(headingGroup,count);section.append(headingRow);
      const tools=document.createElement('div');tools.className='directory-tools';
      const searchWrap=document.createElement('label');searchWrap.className='directory-search';
      const searchLabel=document.createElement('span');searchLabel.className='visually-hidden';searchLabel.textContent=`Search ${title}`;
      const search=document.createElement('input');search.type='search';search.placeholder=`Search ${title.toLowerCase()}…`;search.setAttribute('aria-label',`Search ${title}`);searchWrap.append(searchLabel,search);tools.append(searchWrap);
      const filterGroup=document.createElement('div');filterGroup.className='directory-filters';
      const yearFilter=document.createElement('select');yearFilter.className='directory-filter';yearFilter.setAttribute('aria-label',`Filter ${title} by year`);yearFilter.innerHTML='<option value="">All years</option>'+[1,2,3,4].map(year=>`<option value="${year}">Year ${year}</option>`).join('');yearFilter.hidden=!['Subjects','Divisions'].includes(title);filterGroup.append(yearFilter);
      const activeFilter=document.createElement('select');activeFilter.className='directory-filter';activeFilter.setAttribute('aria-label',`Filter ${title} by status`);activeFilter.innerHTML='<option value="">All statuses</option><option value="true">Active</option><option value="false">Inactive</option>';filterGroup.append(activeFilter);tools.append(filterGroup);section.append(tools);
      const resultSummary=document.createElement('p');resultSummary.className='directory-result-count';section.append(resultSummary);
      const wrap = document.createElement('div'); wrap.className = 'table-wrap';
      const table = document.createElement('table'); const head = document.createElement('thead'); const headRow = document.createElement('tr');
      const fieldLabel=field=>field.replace(/([A-Z])/g, ' $1').replace(/^./,char=>char.toUpperCase());
      for (const field of fields) { const th = document.createElement('th'); th.textContent = fieldLabel(field); headRow.append(th); }
      head.append(headRow); const body = document.createElement('tbody');
      for (const row of rows) {
        const tr = document.createElement('tr');tr.dataset.search=fields.map(field=>String(row[field]??'')).join(' ').toLowerCase();tr.dataset.year=String(row.yearNo??'');tr.dataset.active=String(Boolean(row.active));
        for (const field of fields) {
          const td=document.createElement('td');td.dataset.label=fieldLabel(field);
          if(field==='active'){const badge=document.createElement('span');badge.className=`directory-status ${row[field]?'is-active':'is-inactive'}`;badge.textContent=row[field]?'Active':'Inactive';td.append(badge);}
          else td.textContent=String(row[field]??'');
          if(['facultyCode','subjectCode','divisionCode','roomCode'].includes(field))td.classList.add('directory-record-code');
          tr.append(td);
        }
        const actionCell=document.createElement('td');actionCell.className='directory-row-actions';actionCell.dataset.label='Actions';
        const edit=document.createElement('button');edit.type='button';edit.className='button subtle';edit.textContent='Edit';edit.addEventListener('click',()=>openDirectoryEdit(collections[index][1],row));
        const toggle=document.createElement('button');toggle.type='button';toggle.className='button subtle';toggle.textContent=row.active?'Deactivate':'Activate';toggle.addEventListener('click',async()=>{try{await api(`/api/hod/directory/${collections[index][1]}/${row.id}/active`,{method:'PUT',body:JSON.stringify({active:!row.active})});await loadHodDirectory();showNotice('Directory status updated.');}catch(error){showNotice(error.message,'error');}});
        actionCell.append(edit,toggle);tr.append(actionCell);body.append(tr);
      }
      if (!rows.length) { const tr = document.createElement('tr'); const td = document.createElement('td'); td.className='directory-empty-cell';td.colSpan = fields.length+1; td.textContent = 'No records configured yet.'; tr.append(td); body.append(tr); }
      table.append(head, body); wrap.append(table); section.append(wrap);
      const filterRows=()=>{let visible=0;for(const tr of body.rows){const matchSearch=tr.dataset.search?.includes(search.value.toLowerCase())??false;const matchYear=!yearFilter.value||tr.dataset.year===yearFilter.value;const matchActive=!activeFilter.value||tr.dataset.active===activeFilter.value;tr.hidden=!(matchSearch&&matchYear&&matchActive);if(!tr.hidden)visible++;}resultSummary.textContent=`Showing ${visible} of ${rows.length} ${rows.length===1?'record':'records'}`;};filterRows();
      search.addEventListener('input',filterRows);yearFilter.addEventListener('change',filterRows);activeFilter.addEventListener('change',filterRows);host.append(section);
    }
    renderFacultyEligibility(results[4], results[0], results[1]);
  } catch (error) { showNotice(error.message || 'Could not load department directory.', 'error'); }
}

function renderFacultyEligibility(links, faculty, subjects) {
  const form=$('#facultyEligibilityForm');
  const facultySelect=form.elements.facultyId;
  const subjectSelect=form.elements.subjectId;
  const setChoices=(select, rows, placeholder, labelFor)=>{
    select.replaceChildren();
    const first=document.createElement('option');first.value='';first.textContent=placeholder;first.disabled=true;first.selected=true;select.append(first);
    for(const row of rows.filter(item=>item.active)){
      const option=document.createElement('option');option.value=String(row.id);option.textContent=labelFor(row);select.append(option);
    }
    select.disabled=rows.every(item=>!item.active);
  };
  setChoices(facultySelect,faculty,'Choose faculty',row=>`${row.facultyCode} · ${row.displayName}${row.specialization?` · ${row.specialization}`:''}`);
  setChoices(subjectSelect,subjects,'Choose subject',row=>`Year ${row.yearNo} · ${row.subjectCode} · ${row.name}`);

  const tbody=$('#facultyEligibilityRows');tbody.replaceChildren();
  $('#facultyEligibilityCount').textContent=String(links.length);
  if(!links.length){const row=document.createElement('tr');const cell=document.createElement('td');cell.colSpan=5;cell.className='directory-empty-cell';cell.textContent='No faculty-subject links yet. Add links above to enable timetable assignments.';row.append(cell);tbody.append(row);}
  for(const link of links){
    const row=document.createElement('tr');
    const values=[`${link.facultyCode} · ${link.facultyName}`,link.specialization||'—',`${link.subjectCode} · ${link.subjectName}`,`Year ${link.yearNo}`];
    for(const value of values){const cell=document.createElement('td');cell.textContent=value;row.append(cell);}
    const actionCell=document.createElement('td');
    const remove=document.createElement('button');remove.type='button';remove.className='button subtle';remove.textContent='Remove';remove.addEventListener('click',async()=>{
      try{await api(`/api/hod/directory/eligibility/${link.facultyId}/${link.subjectId}`,{method:'DELETE'});await loadHodDirectory();showNotice('Faculty-subject eligibility removed.');}
      catch(error){showNotice(error.message,'error');}
    });
    actionCell.append(remove);row.append(actionCell);tbody.append(row);
  }
  form.querySelector('button[type="submit"]').disabled=facultySelect.disabled||subjectSelect.disabled;
}

async function addFacultyEligibility(event) {
  event.preventDefault();const form=event.currentTarget;
  try{
    await api('/api/hod/directory/eligibility',{method:'POST',body:JSON.stringify({facultyId:Number(form.elements.facultyId.value),subjectId:Number(form.elements.subjectId.value)})});
    await loadHodDirectory();form.reset();showNotice('Faculty is now eligible to teach this subject.');
  }catch(error){showNotice(error.message,'error');}
}

function openDirectoryEdit(kind, row) {
  const form=$('#directoryEditForm'); form.elements.kind.value=kind; form.elements.id.value=row.id;
  form.elements.code.value=row.facultyCode ?? row.subjectCode ?? row.divisionCode ?? row.roomCode;
  form.elements.name.value=row.displayName ?? row.name ?? row.divisionCode ?? '';
  form.elements.yearNo.value=row.yearNo ?? ''; form.elements.type.value=row.subjectType ?? row.roomType ?? 'THEORY';
  form.elements.capacity.value=row.capacity ?? row.strength ?? '';
  form.elements.email.value=row.email??'';form.elements.phone.value=row.phone??'';form.elements.designation.value=row.designation??'';form.elements.specialization.value=row.specialization??'';form.elements.shortName.value=row.shortName??'';form.elements.requiredConsecutivePeriods.value=row.requiredConsecutivePeriods??1;form.elements.requiredRoomType.value=row.requiredRoomType??row.roomType??'CLASSROOM';form.elements.building.value=row.building??'';form.elements.equipment.value=row.equipment??'';
  for(const selector of ['.edit-year','.edit-type','.edit-capacity']) form.querySelector(selector).hidden=false;
  form.querySelector('.edit-year').hidden=!['subjects','divisions'].includes(kind);
  form.querySelector('.edit-type').hidden=!['subjects','rooms'].includes(kind);
  form.querySelector('.edit-capacity').hidden=!['divisions','rooms'].includes(kind);
  for(const label of $$('#directoryEditForm .edit-faculty'))label.hidden=kind!=='faculty';
  for(const label of $$('#directoryEditForm .edit-subject'))label.hidden=kind!=='subjects';
  for(const label of $$('#directoryEditForm .edit-room'))label.hidden=kind!=='rooms';
  updateSubjectBlockLength(form);
  $('#directoryEditDialog').showModal();
}

async function saveDirectoryEdit(event) {
  event.preventDefault(); const form=event.currentTarget; const kind=form.elements.kind.value;
  const payload={code:form.elements.code.value,name:form.elements.name.value,yearNo:Number(form.elements.yearNo.value||0),type:form.elements.type.value,capacity:Number(form.elements.capacity.value||0),email:form.elements.email.value,phone:form.elements.phone.value,designation:form.elements.designation.value,specialization:form.elements.specialization.value,shortName:form.elements.shortName.value,requiredConsecutivePeriods:Number(form.elements.requiredConsecutivePeriods.value||1),requiredRoomType:form.elements.requiredRoomType.value,building:form.elements.building.value,equipment:form.elements.equipment.value};
  try { await api(`/api/hod/directory/${kind}/${form.elements.id.value}`,{method:'PUT',body:JSON.stringify(payload)}); $('#directoryEditDialog').close(); await loadHodDirectory(); showNotice('Directory record updated.'); }
  catch(error){showNotice(error.message,'error');}
}

async function addHodDirectoryRecord(event) {
  event.preventDefault(); const values = Object.fromEntries(new FormData(event.currentTarget)); const kind = values.kind;
  let body;
  if (kind === 'faculty') body = { facultyCode: values.code, displayName: values.name,email:values.email,phone:values.phone,designation:values.designation,specialization:values.specialization };
  if (kind === 'subjects') body = { subjectCode: values.code, name: values.name, yearNo: Number(values.yearNo), subjectType: values.type,shortName:values.shortName,requiredConsecutivePeriods:Number(values.requiredConsecutivePeriods||1),requiredRoomType:values.requiredRoomType };
  if (kind === 'divisions') body = { divisionCode: values.code, yearNo: Number(values.yearNo), strength: Number(values.strength) };
  if (kind === 'rooms') body = { roomCode: values.code, name: values.name, roomType: values.type, capacity: Number(values.capacity),building:values.building,equipment:values.equipment };
  try { await api(`/api/hod/directory/${kind}`, { method: 'POST', body: JSON.stringify(body) }); event.currentTarget.reset(); updateDirectoryFormFields(); await loadHodDirectory(); showNotice(`${kind} record added.`); }
  catch (error) { showNotice(error.message, 'error'); }
}

function updateDirectoryFormFields() {
  const kind = $('#directoryCreateForm [name="kind"]').value;
  $('#directoryYearField').hidden = !['subjects', 'divisions'].includes(kind);
  $('#directoryTypeField').hidden = !['subjects', 'rooms'].includes(kind);
  $('#directoryCapacityField').hidden = kind !== 'rooms';
  $('#directoryStrengthField').hidden = kind !== 'divisions';
  for(const label of $$('#directoryCreateForm .dir-faculty'))label.hidden=kind!=='faculty';
  for(const label of $$('#directoryCreateForm .dir-subject'))label.hidden=kind!=='subjects';
  for(const label of $$('#directoryCreateForm .dir-room'))label.hidden=kind!=='rooms';
  $('#directoryTypeField label');
  const type = $('#directoryCreateForm [name="type"]');
  type.replaceChildren(...(kind === 'rooms' ? [['CLASSROOM','Classroom'],['LAB','Lab']] : [['THEORY','Theory'],['LAB','Lab']]).map(([value,label]) => { const option=document.createElement('option'); option.value=value; option.textContent=label; return option; }));
  updateSubjectBlockLength($('#directoryCreateForm'));
}

function updateSubjectBlockLength(form) {
  if(form.elements.kind?.value==='subjects'&&form.elements.requiredConsecutivePeriods){
    const select=form.elements.requiredConsecutivePeriods;
    const requested=Number(select.value);
    const lengths=form.elements.type.value==='LAB'?[2,3]:[1];
    select.replaceChildren(...lengths.map(length=>{
      const option=document.createElement('option'); option.value=String(length);
      option.textContent=length===1?'1 period':`${length}-period lab block`;
      return option;
    }));
    select.value=String(lengths.includes(requested)?requested:lengths.at(-1));
  }
}

async function loadHodHistory() {
  try {
    const data=await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/history`);
    const render=(hostId,rows)=>{const host=$(`#${hostId}`), table=document.createElement('table'), head=document.createElement('thead'), body=document.createElement('tbody');
      const keys=rows.length?Object.keys(rows[0]):[]; const header=document.createElement('tr');
      for(const key of keys){const th=document.createElement('th');th.textContent=key.replace(/([A-Z])/g,' $1');header.append(th);} head.append(header);
      for(const row of rows){const tr=document.createElement('tr');for(const key of keys){const td=document.createElement('td');td.textContent=row[key]??'';tr.append(td);}body.append(tr);}
      if(!rows.length){const tr=document.createElement('tr'),td=document.createElement('td');td.colSpan=1;td.textContent='No history recorded yet.';tr.append(td);body.append(tr);}
      table.append(head,body);host.replaceChildren(table);};
    render('historyVersions',data.versions); render('historyApprovals',data.approvals); render('historyAudit',data.audit);
  } catch(error){showNotice(error.message,'error');}
}

const calendarDays=['','Monday','Tuesday','Wednesday','Thursday','Friday','Saturday','Sunday'];
async function loadHodCalendar(){
  if(!state.termId)return;
  try{
    const data=await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/calendar`);
    const first=data.years[0];
    const form=$('#calendarConfigForm');
    form.elements.workingDaysPerWeek.value=first.workingDaysPerWeek;
    form.elements.periodsPerDay.value=first.periodsPerDay;
    form.elements.generationTimeoutSeconds.value=first.generationTimeoutSeconds;
    const table=document.createElement('table'),body=document.createElement('tbody'),head=document.createElement('thead'),header=document.createElement('tr');
    for(const label of ['Year','Working days','Periods per day','Generation limit (seconds)']){const th=document.createElement('th');th.textContent=label;header.append(th);}head.append(header);
    for(const year of data.years){const tr=document.createElement('tr');for(const value of [`Year ${year.yearNo}`,year.workingDaysPerWeek,year.periodsPerDay,year.generationTimeoutSeconds]){const td=document.createElement('td');td.textContent=value;tr.append(td);}body.append(tr);}table.append(head,body);$('#calendarYearRows').replaceChildren(table);
    const configuredTimes=new Map(data.periodTimes.map(item=>[item.periodNo,item]));
    const timesTable=document.createElement('table'),timesHead=document.createElement('thead'),timesBody=document.createElement('tbody'),timesHeader=document.createElement('tr');
    for(const label of ['Period','Start time','End time','Action']){const th=document.createElement('th');th.textContent=label;timesHeader.append(th);}timesHead.append(timesHeader);
    for(let periodNo=1;periodNo<=first.periodsPerDay;periodNo++){
      const current=configuredTimes.get(periodNo),tr=document.createElement('tr'),periodCell=document.createElement('td');periodCell.textContent=`Period ${periodNo}`;tr.append(periodCell);
      const startCell=document.createElement('td'),start=document.createElement('input');start.type='time';start.value=current?.startTime||'';startCell.append(start);tr.append(startCell);
      const endCell=document.createElement('td'),end=document.createElement('input');end.type='time';end.value=current?.endTime||'';endCell.append(end);tr.append(endCell);
      const actionCell=document.createElement('td'),save=document.createElement('button');save.type='button';save.className='button subtle table-action';save.textContent='Save times';save.disabled=!start.value||!end.value;const updateButton=()=>{save.disabled=!start.value||!end.value;};start.addEventListener('input',updateButton);end.addEventListener('input',updateButton);save.addEventListener('click',()=>saveHodPeriodTime(periodNo,start.value,end.value,save));actionCell.append(save);tr.append(actionCell);timesBody.append(tr);
    }
    timesTable.append(timesHead,timesBody);$('#calendarPeriodTimeRows').replaceChildren(timesTable);
    const breaks=document.createElement('table'),breakHead=document.createElement('thead'),breakBody=document.createElement('tbody'),breakHeader=document.createElement('tr');
    for(const label of ['Day','Period','Label','Action']){const th=document.createElement('th');th.textContent=label;breakHeader.append(th);}breakHead.append(breakHeader);
    for(const item of data.nonTeachingPeriods){const tr=document.createElement('tr');for(const value of [calendarDays[item.dayNo]||`Day ${item.dayNo}`,item.periodNo,item.label]){const td=document.createElement('td');td.textContent=value;tr.append(td);}const action=document.createElement('td'),button=document.createElement('button');button.type='button';button.className='button subtle table-action';button.textContent='Remove';button.addEventListener('click',()=>removeHodBreak(item,button));action.append(button);tr.append(action);breakBody.append(tr);}
    if(!data.nonTeachingPeriods.length){const tr=document.createElement('tr'),td=document.createElement('td');td.colSpan=4;td.textContent='No breaks configured.';tr.append(td);breakBody.append(tr);}breaks.append(breakHead,breakBody);$('#calendarBreakRows').replaceChildren(breaks);
  }catch(error){showNotice(error.message||'Could not load term calendar.','error');}
}

function replaceReportTable(hostId,columns,rows,emptyMessage){
  const table=document.createElement('table'),head=document.createElement('thead'),header=document.createElement('tr'),body=document.createElement('tbody');
  for(const column of columns){const th=document.createElement('th');th.textContent=column.label;header.append(th);}head.append(header);
  for(const row of rows){const tr=document.createElement('tr');for(const column of columns){const td=document.createElement('td');td.textContent=row[column.key]??'';tr.append(td);}body.append(tr);}
  if(!rows.length){const tr=document.createElement('tr'),td=document.createElement('td');td.colSpan=columns.length;td.textContent=emptyMessage;tr.append(td);body.append(tr);}
  table.append(head,body);$(`#${hostId}`).replaceChildren(table);
}

async function loadResourceReport(){
  if(!state.termId)return;
  const select=$('#resourceYearSelect'),years=allowedYears(),previous=Number(select.value);
  select.replaceChildren(...years.map(year=>{const option=document.createElement('option');option.value=String(year);option.textContent=`Year ${year}`;return option;}));
  select.value=String(years.includes(previous)?previous:years[0]);
  const year=Number(select.value);
  try{
    const report=await api(`/api/years/${year}/resources?termId=${encodeURIComponent(state.termId)}`);
    $('#resourceStatus').textContent=`Year ${year} · ${report.timetableStatus.replaceAll('_',' ')} · Assigned periods and preferences are based on the current term records.`;
    renderFacultyWorkloadTable(report.faculty,year);
    replaceReportTable('resourceRoomTable',[
      {key:'code',label:'Room'},{key:'name',label:'Name'},{key:'type',label:'Type'},{key:'capacity',label:'Capacity'},{key:'building',label:'Building'},{key:'assignedPeriods',label:'Assigned periods'}
    ],report.rooms,'No active rooms are configured.');
    replaceReportTable('resourceRoomSlots',[
      {key:'roomCode',label:'Room'},{key:'divisionCode',label:'Division'},{key:'dayNo',label:'Day number'},{key:'periodNo',label:'Period'},{key:'subjectCode',label:'Subject'},{key:'facultyName',label:'Faculty'}
    ],report.roomSlots.map(item=>({...item,dayNo:calendarDays[item.dayNo]||`Day ${item.dayNo}`})),'No room assignments exist for this year yet.');
    replaceReportTable('resourceAvailability',[
      {key:'facultyCode',label:'Faculty code'},{key:'facultyName',label:'Faculty name'},{key:'dayNo',label:'Day number'},{key:'periodNo',label:'Period'},{key:'availabilityType',label:'Availability'}
    ],report.facultyAvailability.map(item=>({...item,dayNo:calendarDays[item.dayNo]||`Day ${item.dayNo}`})),'No faculty preferences have been submitted.');
    replaceReportTable('resourceBreaks',[
      {key:'dayNo',label:'Day number'},{key:'periodNo',label:'Period'},{key:'label',label:'Label'}
    ],report.nonTeachingPeriods.map(item=>({...item,dayNo:calendarDays[item.dayNo]||`Day ${item.dayNo}`})),'No non-teaching periods are configured.');
  }catch(error){showNotice(error.message||'Could not load resource reports.','error');}
}

function renderFacultyWorkloadTable(faculty,year){
  const table=document.createElement('table'),head=document.createElement('thead'),body=document.createElement('tbody'),header=document.createElement('tr');
  const columns=[
    {key:'code',label:'Faculty code'},
    {key:'name',label:'Faculty name'},
    {key:'assignedPeriods',label:`Assigned in Year ${year}`},
    {key:'termAssignedPeriods',label:'Assigned across term'},
    {key:'maximumWeeklyPeriods',label:'Maximum weekly periods'}
  ];
  for(const column of columns){const th=document.createElement('th');th.textContent=column.label;header.append(th);}head.append(header);
  for(const item of faculty){
    const row=document.createElement('tr');
    for(const key of ['code','name','assignedPeriods','termAssignedPeriods']){const cell=document.createElement('td');cell.textContent=item[key]??'';row.append(cell);}
    const limitCell=document.createElement('td');
    if(isHod()){
      const editor=document.createElement('div');editor.className='workload-editor';
      const input=document.createElement('input');input.className='workload-limit-input';input.type='number';input.min='1';input.max='65535';input.step='1';input.required=true;
      input.value=item.maximumWeeklyPeriods??'';input.placeholder='Set limit';input.setAttribute('aria-label',`Maximum weekly periods for ${item.name}`);
      const save=document.createElement('button');save.type='button';save.className='button subtle table-action';save.textContent=item.maximumWeeklyPeriods==null?'Set limit':'Save';
      save.addEventListener('click',async()=>{
        const value=Number(input.value);
        if(!Number.isInteger(value)||value<1||value>65535){showNotice('Enter a whole-number weekly limit greater than zero.','error');input.focus();return;}
        save.disabled=true;
        try{
          const result=await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/faculty-workloads/${item.id}`,{method:'PUT',body:JSON.stringify({maximumWeeklyPeriods:value})});
          await loadResourceReport();
          const count=Number(result.submittedYearsMarkedForRevalidation||0);
          showNotice(count?`Workload limit saved. ${count} submitted year${count===1?'':'s'} need revalidation.`:'Workload limit saved.');
        }catch(error){save.disabled=false;showNotice(error.message,'error');}
      });
      editor.append(input,save);limitCell.append(editor);
    }else limitCell.textContent=item.maximumWeeklyPeriods??'Not set';
    row.append(limitCell);body.append(row);
  }
  if(!faculty.length){const row=document.createElement('tr'),cell=document.createElement('td');cell.colSpan=columns.length;cell.textContent='No active faculty are configured for this term.';row.append(cell);body.append(row);}
  table.append(head,body);$('#resourceFacultyTable').replaceChildren(table);
}

async function saveHodCalendar(event){event.preventDefault();const values=Object.fromEntries(new FormData(event.currentTarget));for(const key of Object.keys(values))values[key]=Number(values[key]);
  try{await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/calendar`,{method:'PUT',body:JSON.stringify(values)});await loadHodCalendar();await refreshWorkspace();showNotice('Calendar saved. Submitted years now require validation and resubmission.');}
  catch(error){showNotice(error.message,'error');}}

async function saveHodPeriodTime(periodNo,startTime,endTime,button){
  try{await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/calendar/period-times/${periodNo}`,{method:'PUT',body:JSON.stringify({startTime,endTime})});await loadHodCalendar();showNotice(`Period ${periodNo} times saved.`);}
  catch(error){showNotice(error.message,'error');}
}

async function addHodBreak(event){event.preventDefault();const values=Object.fromEntries(new FormData(event.currentTarget));values.dayNo=Number(values.dayNo);values.periodNo=Number(values.periodNo);
  try{await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/calendar/breaks`,{method:'POST',body:JSON.stringify(values)});event.currentTarget.reset();await loadHodCalendar();await refreshWorkspace();showNotice('Break saved for all four years; submitted years require revalidation.');}
  catch(error){showNotice(error.message,'error');}}

async function removeHodBreak(item,button){
  try{await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/calendar/breaks/${item.dayNo}/${item.periodNo}`,{method:'DELETE'});await loadHodCalendar();await refreshWorkspace();showNotice('Break removed for all four years.');}
  catch(error){showNotice(error.message,'error');}}

async function addAllocation(event) {
  event.preventDefault();
  const form = event.currentTarget;
  const button = form.querySelector('button[type="submit"]');
  const year = Number($('#hodYearSelect').value);
  await withBusy(button, async () => {
    const values = new FormData(form);
    await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/years/${year}/allocations`, {
      method: 'POST', body: JSON.stringify({ divisionId: Number(values.get('divisionId')), subjectId: Number(values.get('subjectId')), weeklyHours: Number(values.get('weeklyHours')) }),
    });
    form.reset(); showNotice('Allocation added in a new approved version.'); await loadHodAllocations(); await refreshWorkspace();
  });
}

async function renderWorkflowPage() {
  const list = $('#workflowStatusList'); list.replaceChildren();
  for (let year = 1; year <= 4; year++) {
    const status = state.yearStatuses.get(year);
    const item = document.createElement('div'); item.className = 'status-list-item';
    const copy = document.createElement('div'); const title = document.createElement('strong'); title.textContent = `Year ${year}`;
    const detail = document.createElement('small'); detail.textContent = status ? yearStatusMessage(status, year) : (isFaculty() ? 'Available through the published faculty view' : 'Status is outside your coordinator scope');
    copy.append(title, detail); const pill = document.createElement('span'); pill.className = 'status-pill';
    if (status) setStatusPill(pill, status.status); else { pill.textContent = isFaculty() ? 'Faculty view' : 'Out of scope'; }
    item.append(copy, pill); list.append(item);
  }
  $('#masterActions').replaceChildren();
  $('#hodReviewCard').hidden = !isHod(); $('#reopenCard').hidden = !isHod();
  if ((isHod() || isAllYearCoordinator()) && state.masterStatus?.status !== 'PUBLISHED') addButton($('#masterActions'), 'Run combined validation', 'primary', runCombinedValidation);
  if (isHod()) addButton($('#masterActions'), 'Refresh workflow status', 'subtle', async () => { await refreshWorkspace(); showNotice('Workflow status refreshed from the backend.'); });
  if (isHod() || isAllYearCoordinator()) {
    setStatusPill($('#masterStatusPill'), state.masterStatus?.status || 'NOT_READY');
    const messages = {
      NOT_READY: 'Combined validation is not ready yet. All four year schedules must be submitted first.',
      VALIDATION_FAILED: 'Combined validation found issues. Correct the affected year schedules, revalidate, and run this check again.',
      AWAITING_HOD_APPROVAL: 'Combined validation passed. The timetable is waiting for an Admin/HOD decision.',
      APPROVED: 'The HOD approved this version. It can be published while its validation remains current.',
      PUBLISHED: 'The master timetable is published and visible to linked Faculty accounts.',
    };
    $('#masterWorkflowMessage').textContent = messages[state.masterStatus?.status] || 'Combined workflow status is unavailable.';
  } else {
    setStatusPill($('#masterStatusPill'), 'NOT_READY');
    $('#masterWorkflowMessage').textContent = 'Combined validation is reserved for the All-Year Coordinator and Admin/HOD. The backend checks that all four years have been submitted.';
  }
  if (state.masterValidation) {
    renderValidation(state.masterValidation, $('#masterValidation'));
  } else if (state.masterStatus?.status === 'PUBLISHED') {
    const result = $('#masterValidation'); result.className = 'validation-result empty-result';
    result.textContent = 'The backend has published this master timetable. Detailed prior validation results are not available through a read API.';
  }
  if (isHod() && state.masterStatus?.status !== 'AWAITING_HOD_APPROVAL' && state.masterStatus?.status !== 'APPROVED') {
    $('#approveButton').disabled = true; $('#rejectButton').disabled = true; $('#publishButton').disabled = true;
  } else if (isHod()) {
    $('#approveButton').disabled = false; $('#rejectButton').disabled = false; $('#publishButton').disabled = state.masterStatus?.status !== 'APPROVED';
  }
}

async function runCombinedValidation(button) {
  await withBusy(button, async () => {
    const result = await api(`/api/master/terms/${encodeURIComponent(state.termId)}/validate`, { method: 'POST' });
    state.lastValidation = result; state.masterValidation = result; renderValidation(result, $('#masterValidation'));
    showNotice(result.valid ? 'Combined four-year validation passed.' : 'Combined validation found issues. Review the messages and correct the affected years.', result.valid ? 'success' : 'error');
    await refreshWorkspace();
  });
}

function parseReopenYears() {
  const raw = $('#reopenYearsInput').value.trim();
  if (!raw) return [];
  const parsed = raw.split(',').map((value) => Number(value.trim()));
  if (parsed.some((year) => !Number.isInteger(year) || year < 1 || year > 4)) throw new Error('Enter year numbers from 1 to 4, separated by commas.');
  return [...new Set(parsed)];
}

async function reviewMaster(decision) {
  const remarks = $('#reviewRemarks').value.trim();
  if (!remarks) { showNotice('Add review remarks before submitting the HOD decision.', 'error'); $('#reviewRemarks').focus(); return; }
  let reopenYears;
  try { reopenYears = decision === 'REJECTED' ? parseReopenYears() : []; } catch (error) { showNotice(error.message, 'error'); return; }
  const verb = decision === 'APPROVED' ? 'Approve' : 'Reject';
  if (!window.confirm(`${verb} the combined timetable using these remarks?`)) return;
  const button = decision === 'APPROVED' ? $('#approveButton') : $('#rejectButton');
  await withBusy(button, async () => {
    const result = await api(`/api/master/terms/${encodeURIComponent(state.termId)}/review`, { method: 'POST', body: JSON.stringify({ decision, remarks, reopenYears }) });
    showNotice(`HOD decision recorded: ${result.status}.`); await refreshWorkspace();
  });
}

async function publishMaster(button) {
  if (!window.confirm('Publish the approved master timetable? Faculty accounts will be able to view their own published sessions.')) return;
  await withBusy(button, async () => {
    const result = await api(`/api/master/terms/${encodeURIComponent(state.termId)}/publish`, { method: 'POST' });
    showNotice(`Master timetable ${result.status.toLowerCase()}.`); await refreshWorkspace();
  });
}

async function reopenYear(button) {
  const year = Number($('#reopenYearSelect').value);
  if (!window.confirm(`Reopen Year ${year}? Later submitted years will require revalidation.`)) return;
  await withBusy(button, async () => {
    const result = await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/years/${year}/reopen`, { method: 'POST' });
    showNotice(`Year ${year} is ${result.status}; later submitted years are marked for revalidation.`);
    await refreshWorkspace();
  });
}

async function resetTermTimetables(button) {
  const term = currentTerm();
  if (!term) { showNotice('Select an academic term before resetting timetables.', 'error'); return; }
  const confirmed = window.confirm(`Clear all active timetable slots for ${term.termCode}? All four years return to IN_PROGRESS and publication is invalidated. HOD allocations and immutable version/audit history are retained.`);
  if (!confirmed) return;
  await withBusy(button, async () => {
    const result = await api(`/api/hod/terms/${encodeURIComponent(state.termId)}/timetables/reset`, { method: 'POST' });
    showNotice(`${result.slotsCleared} active slots cleared. All ${result.yearsReset} years are ready for manual assignment.`);
    await refreshWorkspace();
    if (state.page === 'timetable') await loadYearWorkspace();
    if (state.page === 'workflow') await loadWorkflowPage();
  });
}

async function loadFacultyTimetable() {
  if (!isFaculty() || !state.termId) return;
  const host = $('#facultyTimetable'); host.textContent = 'Loading published timetable…';
  $('#facultyLoadCard').textContent = '';
  try {
    const result = await api(`/api/faculty/me/timetable?termId=${encodeURIComponent(state.termId)}`);
    state.facultyTimetable = result;
    const termCopy = document.createElement('div'); const eyebrow = document.createElement('p'); eyebrow.className = 'eyebrow'; eyebrow.textContent = 'WEEKLY TEACHING LOAD';
    const name = document.createElement('h2'); name.textContent = result.facultyName;
    const info = document.createElement('p'); info.textContent = `${result.facultyCode} · ${result.academicYear} · Semester ${result.semesterNo}`;
    termCopy.append(eyebrow, name, info);
    const number = document.createElement('div'); number.className = 'load-number'; number.textContent = String(result.assignedWeeklyHours);
    const max = document.createElement('small'); max.textContent = ` / ${result.maximumWeeklyHours} periods`; number.append(max);
    $('#facultyLoadCard').replaceChildren(termCopy, number);
    const table = document.createElement('table');
    const head = document.createElement('thead'); const headRow = document.createElement('tr');
    for (const label of ['Year', 'Division', 'Day', 'Period', 'Subject', 'Room']) { const th = document.createElement('th'); th.textContent = label; headRow.append(th); }
    head.append(headRow); const body = document.createElement('tbody');
    for (const entry of result.entries) {
      const row = document.createElement('tr');
      for (const value of [`Year ${entry.yearNo}`, entry.divisionCode, `Day ${entry.dayNo}`, `Period ${entry.periodNo}`, entry.subjectCode, entry.roomCode]) { const td = document.createElement('td'); td.textContent = String(value); row.append(td); }
      body.append(row);
    }
    if (!result.entries.length) { const row = document.createElement('tr'); const cell = document.createElement('td'); cell.colSpan = 6; cell.textContent = 'No published entries for your account in this term.'; row.append(cell); body.append(row); }
    table.append(head, body); host.replaceChildren(table);
    showNotice('Published timetable loaded from the backend.'); renderDashboard();
    await loadFacultyAvailability();
  } catch (error) {
    state.facultyTimetable = null;
    host.textContent = error.message;
    showNotice(error.message, 'error');
  }
}

async function loadFacultyAvailability() {
  if(!isFaculty() || !state.termId) return;
  try { const rows=await api(`/api/faculty/me/availability?termId=${encodeURIComponent(state.termId)}`); const host=$('#facultyAvailability'), table=document.createElement('table'), body=document.createElement('tbody');
    const head=document.createElement('thead'), header=document.createElement('tr'); for(const label of ['Day','Period','Availability','Action']){const th=document.createElement('th');th.textContent=label;header.append(th);}head.append(header);
    for(const item of rows){const tr=document.createElement('tr');for(const value of [`Day ${item.dayNo}`,`Period ${item.periodNo}`,item.availabilityType]){const td=document.createElement('td');td.textContent=value;tr.append(td);}const td=document.createElement('td'),button=document.createElement('button');button.type='button';button.className='button subtle table-action';button.textContent='Remove';button.addEventListener('click',()=>removeFacultyAvailability(item));td.append(button);tr.append(td);body.append(tr);}
    if(!rows.length){const tr=document.createElement('tr'),td=document.createElement('td');td.colSpan=4;td.textContent='No availability preferences submitted.';tr.append(td);body.append(tr);} table.append(head,body);host.replaceChildren(table);
  }catch(error){showNotice(error.message,'error');}
}

async function removeFacultyAvailability(item){
  try{await api(`/api/faculty/me/availability?termId=${encodeURIComponent(state.termId)}&dayNo=${item.dayNo}&periodNo=${item.periodNo}`,{method:'DELETE'});await loadFacultyAvailability();showNotice('Availability preference removed.');}
  catch(error){showNotice(error.message,'error');}
}

async function saveFacultyAvailability(event){event.preventDefault();const values=Object.fromEntries(new FormData(event.currentTarget));values.dayNo=Number(values.dayNo);values.periodNo=Number(values.periodNo);
  try{await api(`/api/faculty/me/availability?termId=${encodeURIComponent(state.termId)}`,{method:'PUT',body:JSON.stringify(values)});event.currentTarget.reset();await loadFacultyAvailability();showNotice('Availability saved.');}catch(error){showNotice(error.message,'error');}}

const authViews = {
  signin: { panel: 'signInPanel', title: 'Welcome back', subtitle: 'Choose your workspace and sign in to continue.' },
  register: { panel: 'registrationPanel', title: 'Create faculty account', subtitle: 'Verify your institutional email, then submit your account for HOD approval.' },
  forgot: { panel: 'forgotPanel', title: 'Reset your password', subtitle: 'We’ll send a short-lived code to your institutional email.' },
  otp: { panel: 'otpPanel', title: 'Check your email', subtitle: 'Enter the six-digit code. It expires after ten minutes.' },
  password: { panel: 'newPasswordPanel', title: 'Create a password', subtitle: 'Use a strong password you have not used elsewhere.' },
  complete: { panel: 'authCompletePanel', title: 'Request complete', subtitle: 'Your request has been received.' },
};

function setAuthView(view) {
  const selected = authViews[view] || authViews.signin;
  for (const panel of $$('.auth-panel')) panel.hidden = panel.id !== selected.panel;
  $('#authTitle').textContent = selected.title;
  $('#authSubtitle').textContent = selected.subtitle;
  hideLoginError();
}

function actualRoleKey(user) {
  if (user?.role === 'ADMIN_HOD') return 'ADMIN_HOD';
  if (user?.role === 'FACULTY') return 'FACULTY';
  if (user?.role === 'COORDINATOR' && user.coordinatorSubtype === 'FIRST_YEAR') return 'FIRST_YEAR';
  if (user?.role === 'COORDINATOR' && user.coordinatorSubtype === 'ALL_YEAR') return 'ALL_YEAR';
  return '';
}

function roleLabelForKey(key) {
  return ({ FACULTY: 'Faculty', FIRST_YEAR: 'First-Year Coordinator', ALL_YEAR: 'All-Year Coordinator', ADMIN_HOD: 'Admin / HOD' })[key] || 'account';
}

function startOtpCooldown(seconds = 60) {
  const button = $('#resendOtpButton');
  if (state.authOtpTimer) clearInterval(state.authOtpTimer);
  let remaining = seconds;
  button.disabled = true;
  button.textContent = `Resend code in ${remaining}s`;
  state.authOtpTimer = setInterval(() => {
    remaining -= 1;
    if (remaining <= 0) {
      clearInterval(state.authOtpTimer);
      state.authOtpTimer = null;
      button.disabled = false;
      button.textContent = 'Resend code';
    } else button.textContent = `Resend code in ${remaining}s`;
  }, 1000);
}

async function loadFacultyAccountApprovals() {
  const list = $('#facultyApprovalList');
  const message = $('#facultyApprovalMessage');
  list.replaceChildren();
  message.hidden = true;
  try {
    const rows = await api('/api/auth/faculty/approvals');
    if (!rows.length) {
      message.textContent = 'No faculty accounts are waiting for review.';
      message.hidden = false;
      return;
    }
    for (const row of rows) {
      const card = document.createElement('section');
      card.className = 'surface faculty-approval-card';
      const heading = document.createElement('div');
      heading.className = 'section-heading compact';
      const title = document.createElement('div');
      const eyebrow = document.createElement('p'); eyebrow.className = 'eyebrow'; eyebrow.textContent = `REGISTRATION #${row.registrationId}`;
      const name = document.createElement('h2'); name.textContent = row.fullName;
      title.append(eyebrow, name);
      const status = document.createElement('span'); status.className = 'status-pill warning'; status.textContent = 'Pending HOD approval';
      heading.append(title, status);
      const details = document.createElement('div'); details.className = 'faculty-approval-details';
      const detailRows = [
        ['Employee ID', row.employeeId], ['Institutional email', row.email], ['Requested username', row.username],
        ['Registered', formatApprovalDate(row.registeredAt)], ['Email verification', row.emailVerified ? 'Verified' : 'Not verified'],
        ['Master employee ID', row.masterEmployeeId], ['Master record name', row.masterName], ['Master record email', row.masterEmail],
      ];
      for (const [label, value] of detailRows) {
        const item = document.createElement('div'); item.className = 'faculty-approval-detail';
        const caption = document.createElement('span'); caption.textContent = label;
        const content = document.createElement('strong'); content.textContent = value == null || value === '' ? 'Not provided' : String(value);
        item.append(caption, content); details.append(item);
      }
      const reasonLabel = document.createElement('label'); reasonLabel.className = 'approval-reason-label';
      reasonLabel.textContent = 'Rejection reason (required if rejecting)';
      const reason = document.createElement('textarea'); reason.rows = 2; reason.maxLength = 500; reason.placeholder = 'Explain what needs to be corrected';
      reasonLabel.append(reason);
      const actions = document.createElement('div'); actions.className = 'action-row';
      const approve = document.createElement('button'); approve.type = 'button'; approve.className = 'button primary'; approve.textContent = 'Approve account';
      const reject = document.createElement('button'); reject.type = 'button'; reject.className = 'button danger'; reject.textContent = 'Reject registration';
      approve.addEventListener('click', async () => {
        approve.disabled = true; reject.disabled = true;
        try {
          await api(`/api/auth/faculty/approvals/${row.registrationId}/decision`, { method: 'POST', body: JSON.stringify({ approve: true }) });
          showNotice(`Faculty account for ${row.fullName} was approved.`);
          await loadFacultyAccountApprovals();
        } catch (error) { showNotice(error.message, 'error'); approve.disabled = false; reject.disabled = false; }
      });
      reject.addEventListener('click', async () => {
        if (!reason.value.trim()) { reason.setCustomValidity('Enter a reason before rejecting this account.'); reason.reportValidity(); return; }
        reason.setCustomValidity(''); approve.disabled = true; reject.disabled = true;
        try {
          await api(`/api/auth/faculty/approvals/${row.registrationId}/decision`, { method: 'POST', body: JSON.stringify({ approve: false, reason: reason.value.trim() }) });
          showNotice(`Faculty account registration for ${row.fullName} was rejected.`);
          await loadFacultyAccountApprovals();
        } catch (error) { showNotice(error.message, 'error'); approve.disabled = false; reject.disabled = false; }
      });
      actions.append(approve, reject);
      card.append(heading, details, reasonLabel, actions);
      list.append(card);
    }
  } catch (error) {
    message.textContent = `Could not load approval requests: ${error.message}`;
    message.classList.add('error');
    message.hidden = false;
  }
}

function formatApprovalDate(value) {
  if (!value) return 'Not available';
  const date = new Date(value);
  return Number.isNaN(date.valueOf()) ? String(value) : date.toLocaleString();
}

$('#loginForm').addEventListener('submit', async (event) => {
  event.preventDefault(); hideLoginError();
  const button = $('#loginButton'); button.disabled = true; button.textContent = 'Signing in…';
  const values = Object.fromEntries(new FormData(event.currentTarget));
  try {
    const response = await api('/api/auth/login', { method: 'POST', body: JSON.stringify(values) });
    const actualRole = actualRoleKey(response.user);
    if (actualRole !== state.selectedLoginRole) {
      showLoginError(`This account is assigned to ${roleLabelForKey(actualRole)}. Choose that sign-in option and try again.`);
      return;
    }
    state.token = response.accessToken;
    sessionStorage.setItem('ttToken', state.token);
    $('#password').value = '';
    await boot();
  } catch (error) {
    state.token = ''; sessionStorage.removeItem('ttToken');
    showLoginError(error.message || 'Sign-in failed. Check your department code, account name and password.');
  } finally { button.disabled = false; button.innerHTML = 'Sign in <span aria-hidden="true">→</span>'; }
});

$$('[data-login-role]').forEach((button) => button.addEventListener('click', () => {
  state.selectedLoginRole = button.dataset.loginRole;
  $$('[data-login-role]').forEach((tab) => {
    const active = tab === button;
    tab.classList.toggle('active', active);
    tab.setAttribute('aria-pressed', String(active));
  });
  hideLoginError();
}));

$('#showRegistration').addEventListener('click', () => setAuthView('register'));
$('#forgotPasswordLink').addEventListener('click', () => setAuthView('forgot'));
$$('[data-auth-view="signin"]').forEach((button) => button.addEventListener('click', () => {
  state.authChallengeId = null; state.authChallengeType = null;
  if (state.authOtpTimer) clearInterval(state.authOtpTimer);
  state.authOtpTimer = null; $('#resendOtpButton').disabled = false; $('#resendOtpButton').textContent = 'Resend code';
  setAuthView('signin');
}));
$$('[data-password-toggle]').forEach((button) => button.addEventListener('click', () => {
  const input = document.getElementById(button.dataset.passwordToggle);
  const show = input.type === 'password'; input.type = show ? 'text' : 'password';
  button.textContent = show ? 'Hide' : 'Show'; button.setAttribute('aria-label', `${show ? 'Hide' : 'Show'} password`);
}));

$('#registrationForm').addEventListener('submit', async (event) => {
  event.preventDefault(); hideLoginError();
  const button = $('#registerButton'); button.disabled = true; button.textContent = 'Sending code…';
  try {
    const result = await api('/api/auth/faculty/register', { method: 'POST', body: JSON.stringify(Object.fromEntries(new FormData(event.currentTarget))) });
    state.authChallengeId = result.challengeId; state.authChallengeType = 'REGISTRATION';
    $('#otpDestination').textContent = `If the details match the faculty directory, a verification code was sent to ${$('#registerEmail').value.trim()}.`;
    $('#otpForm').reset(); setAuthView('otp'); startOtpCooldown();
  } catch (error) { showLoginError(error.message || 'Registration could not be started. Check your details or contact Admin/HOD.'); }
  finally { button.disabled = false; button.textContent = 'Send verification code'; }
});

$('#forgotForm').addEventListener('submit', async (event) => {
  event.preventDefault(); hideLoginError();
  const button = $('#forgotButton'); button.disabled = true; button.textContent = 'Checking account…';
  try {
    const result = await api('/api/auth/faculty/forgot-password', { method: 'POST', body: JSON.stringify(Object.fromEntries(new FormData(event.currentTarget))) });
    if (!result.challengeId) {
      $('#authCompleteTitle').textContent = 'Check your institutional email';
      $('#authCompleteMessage').textContent = result.message;
      setAuthView('complete');
      return;
    }
    state.authChallengeId = result.challengeId; state.authChallengeType = 'PASSWORD_RESET';
    $('#otpDestination').textContent = `If the account is eligible, a reset code was sent to ${$('#forgotEmail').value.trim()}.`;
    $('#otpForm').reset(); setAuthView('otp'); startOtpCooldown();
  } catch (error) { showLoginError(error.message || 'The reset request could not be started.'); }
  finally { button.disabled = false; button.textContent = 'Send reset code'; }
});

$('#otpForm').addEventListener('submit', async (event) => {
  event.preventDefault(); hideLoginError();
  const button = $('#verifyOtpButton'); button.disabled = true; button.textContent = 'Verifying…';
  try {
    await api('/api/auth/faculty/verify-otp', { method: 'POST', body: JSON.stringify({ challengeId: state.authChallengeId, otp: $('#otpCode').value.trim() }) });
    $('#otpCode').value = '';
    if (state.authOtpTimer) clearInterval(state.authOtpTimer);
    state.authOtpTimer = null;
    setAuthView('password');
  } catch (error) { showLoginError(error.message || 'That verification code could not be confirmed.'); }
  finally { button.disabled = false; button.textContent = 'Verify code'; }
});

$('#resendOtpButton').addEventListener('click', async (event) => {
  const button = event.currentTarget; button.disabled = true;
  try { await api('/api/auth/faculty/resend-otp', { method: 'POST', body: JSON.stringify({ challengeId: state.authChallengeId }) }); hideLoginError(); startOtpCooldown(); }
  catch (error) { showLoginError(error.message || 'A new code could not be sent.'); button.disabled = false; }
});

$('#newPasswordForm').addEventListener('submit', async (event) => {
  event.preventDefault(); hideLoginError();
  const button = $('#savePasswordButton'); button.disabled = true; button.textContent = 'Saving…';
  try {
    const result = await api('/api/auth/faculty/password', { method: 'POST', body: JSON.stringify({ challengeId: state.authChallengeId, password: $('#newPassword').value, confirmPassword: $('#confirmPassword').value }) });
    $('#newPasswordForm').reset();
    $('#authCompleteTitle').textContent = state.authChallengeType === 'REGISTRATION' ? 'Account awaiting HOD approval' : 'Password updated';
    $('#authCompleteMessage').textContent = result.message;
    setAuthView('complete');
  } catch (error) { showLoginError(error.message || 'The password could not be saved.'); }
  finally { button.disabled = false; button.textContent = 'Save password'; }
});

$('#returnToSignIn').addEventListener('click', () => {
  state.authChallengeId = null; state.authChallengeType = null;
  setAuthView('signin');
});

$('#logoutButton').addEventListener('click', () => {
  state.token = ''; state.user = null; state.terms = []; state.termId = ''; state.facultyTimetable = null;
  sessionStorage.removeItem('ttToken'); hideLoginError(); showLoginView();
});

$('#refreshButton').addEventListener('click', async () => {
  try { await loadTerms(); await refreshWorkspace(); if (state.page === 'timetable') await loadYearWorkspace(); if (state.page === 'allocations') await loadHodAllocations(); if (state.page === 'calendar') await loadHodCalendar(); if (state.page === 'resources') await loadResourceReport(); if (state.page === 'faculty-approvals') await loadFacultyAccountApprovals(); if (state.page === 'faculty') {await loadFacultyTimetable();await loadFacultyAvailability();} showNotice('Workspace refreshed from the backend.'); }
  catch (error) { showNotice(error.message, 'error'); }
});

$('#termSelect').addEventListener('change', async (event) => {
  state.termId = event.target.value; state.facultyTimetable = null; state.masterValidation = null;
  await refreshWorkspace();
  if (state.page === 'timetable') await loadYearWorkspace();
  if (state.page === 'allocations') await loadHodAllocations();
  if (state.page === 'calendar') await loadHodCalendar();
  if (state.page === 'resources') await loadResourceReport();
  if (state.page === 'faculty') await loadFacultyTimetable();
});

$('#timetableYearSelect').addEventListener('change', loadYearWorkspace);
$('#validateYearButton').addEventListener('click', (event) => validateYear(event.currentTarget));
$('#timetableViewSelect').addEventListener('change', updateGridResourceOptions);
$('#gridResourceSelect').addEventListener('change', () => { if(state.yearConfig)renderTimetableGrid(state.entries,state.yearConfig,currentYear()); });
$('#hodYearSelect').addEventListener('change', loadHodAllocations);
$('#reloadDirectoryButton').addEventListener('click', loadHodDirectory);
$('#reloadHistoryButton').addEventListener('click', loadHodHistory);
$('#reloadFacultyApprovals').addEventListener('click', loadFacultyAccountApprovals);
$('#reloadCalendarButton').addEventListener('click', loadHodCalendar);
$('#resourceYearSelect').addEventListener('change',loadResourceReport);
$('#directoryCreateForm').addEventListener('submit', addHodDirectoryRecord);
$('#facultyEligibilityForm').addEventListener('submit', addFacultyEligibility);
$('#directoryEditForm').addEventListener('submit', saveDirectoryEdit);
$('#slotAssignForm').addEventListener('submit', saveSlotAssignment);
$('#slotAssignForm').addEventListener('change', (event) => {
  if (event.target.name === 'divisionId' || event.target.name === 'subjectId') {
    refreshAssignmentChoices(true);
  } else if (event.target.name === 'dayNo' || event.target.name === 'periodNo') {
    refreshAssignmentAvailability();
  }
});
$('#clearSlotAssignment').addEventListener('click', clearSlotAssignment);
$('#cancelSlotAssign').addEventListener('click', () => $('#slotAssignDialog').close());
$('#closeSlotAssign').addEventListener('click', () => $('#slotAssignDialog').close());
$('#cancelDirectoryEdit').addEventListener('click', () => $('#directoryEditDialog').close());
$('#directoryCreateForm [name="kind"]').addEventListener('change', updateDirectoryFormFields);
$('#directoryCreateForm [name="type"]').addEventListener('change', () => updateSubjectBlockLength($('#directoryCreateForm')));
$('#directoryEditForm [name="type"]').addEventListener('change', () => updateSubjectBlockLength($('#directoryEditForm')));
updateDirectoryFormFields();
$('#addAllocationForm').addEventListener('submit', addAllocation);
$('#approveButton').addEventListener('click', () => reviewMaster('APPROVED'));
$('#rejectButton').addEventListener('click', () => reviewMaster('REJECTED'));
$('#publishButton').addEventListener('click', () => publishMaster($('#publishButton')));
$('#reopenButton').addEventListener('click', () => reopenYear($('#reopenButton')));
$('#resetTimetablesButton').addEventListener('click', () => resetTermTimetables($('#resetTimetablesButton')));
$('#loadFacultyButton').addEventListener('click', loadFacultyTimetable);
$('#facultyAvailabilityForm').addEventListener('submit', saveFacultyAvailability);
$('#calendarConfigForm').addEventListener('submit', saveHodCalendar);
$('#calendarBreakForm').addEventListener('submit', addHodBreak);
$('#menuButton').addEventListener('click', () => {
  const open = !$('#sidebar').classList.contains('open');
  $('#sidebar').classList.toggle('open', open); $('#mobileScrim').hidden = !open; $('#menuButton').setAttribute('aria-expanded', String(open));
});
$('#mobileScrim').addEventListener('click', closeMobileMenu);
$('#refreshButton').addEventListener('keydown', (event) => { if (event.key === 'Escape') closeMobileMenu(); });

boot();
