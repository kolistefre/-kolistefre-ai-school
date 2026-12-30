import { initializeApp } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut,
  onAuthStateChanged,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  query,
  where,
  serverTimestamp,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";
import {
  FIRESTORE_DATABASE_ID,
  FIREBASE_CONFIG,
  DEFAULT_PRIVACY_POLICY,
  DEFAULT_TERMS_AND_CONDITIONS,
  COPYRIGHT_LINE,
  renderPlainLegalContent,
} from "./legal-content.js";
import {
  renderAdminConsole,
  renderTeacherStudio,
  renderStaffDesk,
  renderBatchManagerPanel,
  renderStudentDataPanel,
  bindRolePanelEvents,
} from "./role-panels.js";

const PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.aistudio.vidyawallah.xkqrmp";
const SUPPORT_EMAIL = "kolistefre54@gmail.com";
const MASTER_ADMIN_EMAIL = "kolistefre54@gmail.com";
const MAX_BATCHES_PER_STUDENT = 10;

const app = initializeApp(FIREBASE_CONFIG);
const auth = getAuth(app);
const db = getFirestore(app, FIRESTORE_DATABASE_ID);
const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: "select_account" });

const EXAM_GOALS = [
  { key: "ALL", label: "All Goals" },
  { key: "IIT_JEE", label: "IIT JEE" },
  { key: "NEET", label: "NEET" },
  { key: "UPSC", label: "UPSC" },
  { key: "BOARDS_10", label: "Class 10" },
  { key: "BOARDS_12", label: "Class 12" },
];

const FEEDBACK_CATEGORIES = [
  "App Experience",
  "Live Classes / Zoom",
  "Courses & Content",
  "Desktop Website",
  "Feature Request",
  "Other",
];

const RATING_LABELS = {
  1: "Needs Improvement",
  2: "Fair",
  3: "Good",
  4: "Very Good",
  5: "Excellent",
};

const state = {
  authReady: false,
  user: null,
  roleLabel: "Student",
  isTeacherOrAdmin: false,
  isMasterAdmin: false,
  isTeacher: false,
  isStaff: false,
  isBatchManager: false,
  isStudentDataViewer: false,
  managedBatchId: "",
  managedBatchTitle: "",
  adminTab: "overview",
  teacherTab: "live",
  staffTab: "tickets",
  editingCourseId: null,
  adminStudentSearch: "",
  draftQuestions: [{ question: "", options: ["", "", "", ""], correctIndex: 0 }],
  route: "explore",
  batchFilter: "ALL",
  batchSearch: "",
  selectedSessionId: null,
  authError: "",
  profile: null,
  myStudentRecord: null,
  myDeletedGlobal: null,
  courses: [],
  archivedIds: new Set(),
  enrollments: [],
  blockedBatchIds: new Set(),
  liveSessions: [],
  liveChatMessages: [],
  livePolls: [],
  livePollVotes: [],
  allPolls: [],
  liveClassNotes: [],
  batchNotifications: [],
  quizzes: [],
  quizAttempts: [],
  studyNotes: [],
  supportTickets: [],
  allSupportTickets: [],
  staffSupportTickets: [],
  allStudentRecords: [],
  staffStudentRecords: [],
  batchStudentRecords: [],
  batchTeam: [],
  roleGrants: [],
  coupons: [],
  managerLogs: [],
  deletedAccounts: [],
  gatewayConfig: null,
  helpline: null,
  feedback: [],
  feedbackLoaded: false,
  feedbackError: "",
  feedbackFilter: "ALL",
  feedbackRating: 5,
  feedbackCategory: "App Experience",
  feedbackDraft: "",
  feedbackAuthorName: "",
  feedbackSubmitting: false,
  feedbackUnsub: null,
  legalPages: {
    privacyPolicy: null,
    termsAndConditions: null,
  },
  legalEditing: null,
  legalSaving: false,
  legalUnsubs: [],
  roleGrantUnsub: null,
  unsubs: [],
  sessionUnsubs: [],
  activeQuiz: null,
};

const els = {
  sidebar: document.getElementById("sidebar"),
  sidebarBackdrop: document.getElementById("sidebarBackdrop"),
  menuBtn: document.getElementById("menuBtn"),
  pageTitle: document.getElementById("pageTitle"),
  topbarRight: document.getElementById("topbarRight"),
  mainContent: document.getElementById("mainContent"),
  liveBadge: document.getElementById("liveBadge"),
  navList: document.getElementById("navList"),
  roleNavSection: document.getElementById("roleNavSection"),
  roleNavList: document.getElementById("roleNavList"),
  navRoleAdmin: document.getElementById("navRoleAdmin"),
  navRoleTeacher: document.getElementById("navRoleTeacher"),
  navRoleStaff: document.getElementById("navRoleStaff"),
  navRoleManager: document.getElementById("navRoleManager"),
  navRoleStudentData: document.getElementById("navRoleStudentData"),
  themeToggleBtn: document.getElementById("themeToggleBtn"),
  themeLabel: document.getElementById("themeLabel"),
  themeIcon: document.getElementById("themeIcon"),
  modalRoot: document.getElementById("modalRoot"),
  toastWrap: document.getElementById("toastWrap"),
};

// ---------------- Safety & Formatting Helpers ----------------

function esc(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}

function safeUrl(raw) {
  const s = String(raw ?? "").trim();
  if (!s) return "";
  if (/^https?:\/\//i.test(s)) return s;
  return "";
}

function safeCoverUrl(raw) {
  const s = String(raw ?? "").trim();
  if (!s) return "";
  if (/^https?:\/\//i.test(s)) return s;
  if (/^data:image\/(png|jpeg|jpg|webp);base64,/i.test(s)) return s;
  return "";
}

function sanitizeDocId(raw) {
  const clean = String(raw ?? "")
    .replace(/[^a-zA-Z0-9_\-]/g, "_")
    .replace(/_+/g, "_")
    .slice(0, 110);
  return clean || `id_${Date.now()}`;
}

function examLabel(key) {
  return EXAM_GOALS.find((g) => g.key === key)?.label || key || "General";
}

function isZoomUrl(raw) {
  const s = String(raw ?? "").trim().toLowerCase();
  return s.includes("zoom.us/") || s.startsWith("zoommtg://");
}

function isYouTubeUrl(raw) {
  const s = String(raw ?? "").trim().toLowerCase();
  return s.includes("youtube.com/") || s.includes("youtu.be/");
}

function isAudioUrl(raw) {
  const s = String(raw ?? "").trim().toLowerCase().split("?")[0];
  return [".mp3", ".m4a", ".aac", ".wav", ".ogg", ".opus"].some((ext) => s.endsWith(ext));
}

function extractZoomMeetingId(raw) {
  const s = String(raw ?? "");
  const match = s.match(/\/(?:j|w|wc\/join|s)\/(\d{9,12})/i);
  if (match) return match[1].replace(/(\d{3})(\d{3,4})(\d{3,4})/, "$1 $2 $3");
  return "";
}

function extractZoomPasscode(raw) {
  const s = String(raw ?? "");
  const match = s.match(/[?&]pwd=([^&#]+)/i);
  return match ? decodeURIComponent(match[1]) : "";
}

function formatTime(ms) {
  if (!ms) return "";
  try {
    return new Date(ms).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
  } catch {
    return "";
  }
}

function formatDate(tsOrMs) {
  if (!tsOrMs) return "";
  let d = null;
  if (typeof tsOrMs === "number") d = new Date(tsOrMs);
  else if (tsOrMs?.toDate) d = tsOrMs.toDate();
  if (!d || Number.isNaN(d.getTime())) return "";
  return d.toLocaleDateString([], { day: "2-digit", month: "short", year: "numeric" });
}

function toast(msg) {
  const node = document.createElement("div");
  node.className = "toast";
  node.textContent = msg;
  els.toastWrap.appendChild(node);
  setTimeout(() => node.remove(), 3400);
}

async function copyText(text, label = "Copied") {
  try {
    await navigator.clipboard.writeText(text);
    toast(`${label} copied to clipboard`);
  } catch {
    toast(`Copy manually: ${text}`);
  }
}

function openModal(html) {
  els.modalRoot.innerHTML = `<div class="modal-backdrop" id="modalBackdrop">${html}</div>`;
  const backdrop = document.getElementById("modalBackdrop");
  backdrop?.addEventListener("click", (e) => {
    if (e.target === backdrop) closeModal();
  });
}

function closeModal() {
  els.modalRoot.innerHTML = "";
  state.activeQuiz = null;
}

// ---------------- Theme & Navigation ----------------

function initTheme() {
  const saved = localStorage.getItem("kolistefre_theme");
  const isDark = saved === "dark";
  document.body.classList.toggle("dark", isDark);
  syncThemeButton();
}

function syncThemeButton() {
  const isDark = document.body.classList.contains("dark");
  els.themeLabel.textContent = isDark ? "Light Mode" : "Dark Mode";
  els.themeIcon.textContent = isDark ? "\u2600\uFE0F" : "\uD83C\uDF19";
}

els.themeToggleBtn?.addEventListener("click", () => {
  document.body.classList.toggle("dark");
  localStorage.setItem("kolistefre_theme", document.body.classList.contains("dark") ? "dark" : "light");
  syncThemeButton();
});

els.menuBtn?.addEventListener("click", () => {
  els.sidebar.classList.toggle("open");
  els.sidebarBackdrop.classList.toggle("open");
});

els.sidebarBackdrop?.addEventListener("click", () => {
  els.sidebar.classList.remove("open");
  els.sidebarBackdrop.classList.remove("open");
});

els.navList?.addEventListener("click", (e) => {
  const btn = e.target.closest("[data-route]");
  if (!btn) return;
  navigate(btn.dataset.route);
});

els.roleNavList?.addEventListener("click", (e) => {
  const btn = e.target.closest("[data-route]");
  if (!btn) return;
  navigate(btn.dataset.route);
});

function syncRoleNavVisibility() {
  const showAdmin = state.isMasterAdmin;
  const showTeacher = state.isMasterAdmin || state.isTeacher;
  const showStaff = state.isMasterAdmin || state.isStaff;
  const showManager = state.isMasterAdmin || state.isBatchManager;
  const showViewer = state.isMasterAdmin || state.isStudentDataViewer;
  const anyRole = showAdmin || showTeacher || showStaff || showManager || showViewer;
  els.roleNavSection?.classList.toggle("hidden", !anyRole);
  els.navRoleAdmin?.classList.toggle("hidden", !showAdmin);
  els.navRoleTeacher?.classList.toggle("hidden", !showTeacher);
  els.navRoleStaff?.classList.toggle("hidden", !showStaff);
  els.navRoleManager?.classList.toggle("hidden", !showManager);
  els.navRoleStudentData?.classList.toggle("hidden", !showViewer);
}

const HASH_ROUTES = new Set(["feedback", "privacy", "terms"]);

function syncNavHighlight() {
  document.querySelectorAll(".nav-item").forEach((el) => {
    el.classList.toggle("active", el.dataset.route === state.route);
  });
  document.querySelectorAll(".sidebar-legal [data-nav-footer]").forEach((el) => {
    el.style.fontWeight = el.dataset.navFooter === state.route ? "800" : "";
    el.style.color = el.dataset.navFooter === state.route ? "var(--primary)" : "";
  });
}

function navigate(route) {
  state.route = route;
  if (state.legalEditing && route !== "privacy" && route !== "terms") {
    state.legalEditing = null;
  }
  if (HASH_ROUTES.has(route) && window.location.hash !== `#${route}`) {
    history.replaceState(null, "", `#${route}`);
  } else if (!HASH_ROUTES.has(route) && HASH_ROUTES.has(window.location.hash.replace(/^#/, ""))) {
    history.replaceState(null, "", window.location.pathname + window.location.search);
  }
  syncNavHighlight();
  els.sidebar.classList.remove("open");
  els.sidebarBackdrop.classList.remove("open");
  render();
  window.scrollTo({ top: 0, behavior: "smooth" });
}

// ---------------- Firebase Auth & Subscriptions ----------------

function clearUnsubs(list) {
  while (list.length) {
    const fn = list.pop();
    try {
      fn();
    } catch {
      // ignore cleanup error
    }
  }
}

async function handleSignIn() {
  state.authError = "";
  try {
    await signInWithPopup(auth, googleProvider);
    toast("Signed in successfully!");
  } catch (err) {
    console.error("Sign-in error:", err);
    if (err?.code === "auth/unauthorized-domain") {
      state.authError =
        `This domain (${window.location.hostname}) is not yet authorized in Firebase Authentication. ` +
        `Please add "${window.location.hostname}" under Firebase Console → Authentication → Settings → Authorized domains.`;
    } else if (err?.code === "auth/popup-blocked") {
      state.authError = "Your browser blocked the Google sign-in popup. Please allow popups for this site and try again.";
    } else if (err?.code === "auth/popup-closed-by-user") {
      state.authError = "Sign-in window was closed before finishing. Click below to try again.";
    } else {
      state.authError = err?.message || "Could not sign in with Google. Please try again.";
    }
    render();
  }
}

async function handleSignOut() {
  clearUnsubs(state.sessionUnsubs);
  clearUnsubs(state.unsubs);
  await signOut(auth);
  toast("Signed out");
}

function resetRoleState() {
  state.isMasterAdmin = false;
  state.isTeacherOrAdmin = false;
  state.isTeacher = false;
  state.isStaff = false;
  state.isBatchManager = false;
  state.isStudentDataViewer = false;
  state.managedBatchId = "";
  state.managedBatchTitle = "";
  state.roleLabel = "Student";
  state.roleGrants = [];
  state.allStudentRecords = [];
  state.allSupportTickets = [];
  state.staffSupportTickets = [];
  state.staffStudentRecords = [];
  state.batchStudentRecords = [];
  state.batchTeam = [];
  state.coupons = [];
  state.managerLogs = [];
  state.deletedAccounts = [];
  state.allPolls = [];
  state.gatewayConfig = null;
  state.myStudentRecord = null;
  state.myDeletedGlobal = null;
  if (state.roleGrantUnsub) {
    try { state.roleGrantUnsub(); } catch {}
    state.roleGrantUnsub = null;
  }
  syncRoleNavVisibility();
}

async function detectUserRole(user) {
  resetRoleState();
  const emailLower = (user.email || "").trim().toLowerCase();
  if (emailLower === MASTER_ADMIN_EMAIL && user.emailVerified) {
    state.isMasterAdmin = true;
    state.isTeacherOrAdmin = true;
    state.isTeacher = true;
    state.isStaff = true;
    state.isBatchManager = true;
    state.isStudentDataViewer = true;
    state.roleLabel = "Master Admin";
    syncRoleNavVisibility();
    return;
  }
  if (!emailLower || !user.emailVerified) return;

  try {
    const [teacherSnap, staffSnap, mgrSnap] = await Promise.all([
      getDoc(doc(db, "teacherAccessEmails", emailLower)),
      getDoc(doc(db, "staffAccessEmails", emailLower)),
      getDoc(doc(db, "batchManagerEmails", emailLower)),
    ]);
    if (mgrSnap.exists()) {
      const mData = mgrSnap.data() || {};
      state.isBatchManager = true;
      state.managedBatchId = String(mData.managedBatchId || "");
      state.managedBatchTitle = String(mData.managedBatchTitle || "");
      state.roleLabel = "Batch Manager";
    }
    if (teacherSnap.exists() && staffSnap.exists()) {
      state.isTeacher = true;
      state.isStaff = true;
      state.isTeacherOrAdmin = true;
      state.roleLabel = "Teacher & Staff";
    } else if (teacherSnap.exists()) {
      state.isTeacher = true;
      state.isTeacherOrAdmin = true;
      if (!state.isBatchManager) state.roleLabel = "Teacher";
    } else if (staffSnap.exists()) {
      state.isStaff = true;
      if (!state.isBatchManager) state.roleLabel = "Staff";
    }
  } catch {
    // keep Student fallback if role docs unreadable
  }

  // Also check roleGrants for STUDENT_DATA_VIEWER or managed batch metadata
  try {
    const q = query(collection(db, "roleGrants"), where("email", "==", emailLower));
    state.roleGrantUnsub = onSnapshot(
      q,
      (snap) => {
        snap.docs.forEach((d) => {
          const g = d.data() || {};
          if (g.role === "STUDENT_DATA_VIEWER") {
            state.isStudentDataViewer = true;
            if (!state.isTeacher && !state.isStaff && !state.isBatchManager) {
              state.roleLabel = "Student Data Viewer";
            }
          }
          if (g.role === "BATCH_MANAGER" && g.managedBatchId && !state.managedBatchId) {
            state.isBatchManager = true;
            state.managedBatchId = String(g.managedBatchId);
            state.managedBatchTitle = String(g.managedBatchTitle || "");
            state.roleLabel = "Batch Manager";
          }
        });
        syncRoleNavVisibility();
        render();
      },
      () => {}
    );
  } catch {
    // ignore if listener cannot start
  }
  syncRoleNavVisibility();
}

async function ensureStudentProfile(user) {
  const ref = doc(db, "users", user.uid);
  const snap = await getDoc(ref);
  if (!snap.exists()) {
    const displayName = (user.displayName || user.email?.split("@")[0] || "Student").slice(0, 80);
    await setDoc(ref, {
      userId: user.uid,
      displayName,
      examGoal: "IIT_JEE",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  }
}

function attachUserListeners(user) {
  clearUnsubs(state.unsubs);

  state.unsubs.push(
    onSnapshot(
      doc(db, "users", user.uid),
      (snap) => {
        state.profile = snap.exists() ? snap.data() : null;
        render();
      },
      () => {}
    )
  );

  state.unsubs.push(
    onSnapshot(
      collection(db, "courses"),
      (snap) => {
        state.courses = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      },
      () => {}
    )
  );

  state.unsubs.push(
    onSnapshot(
      collection(db, "archivedBatches"),
      (snap) => {
        state.archivedIds = new Set(snap.docs.map((d) => d.id));
        render();
      },
      () => {}
    )
  );

  state.unsubs.push(
    onSnapshot(
      collection(db, "users", user.uid, "enrollments"),
      (snap) => {
        state.enrollments = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      },
      () => {}
    )
  );

  state.unsubs.push(
    onSnapshot(
      query(collection(db, "batchStudentRestrictions"), where("studentUid", "==", user.uid)),
      (snap) => {
        const blocked = new Set();
        snap.docs.forEach((d) => {
          const data = d.data();
          if (data.blocked === true && data.batchId) blocked.add(data.batchId);
        });
        state.blockedBatchIds = blocked;
        render();
      },
      () => {}
    )
  );

  state.unsubs.push(
    onSnapshot(
      collection(db, "liveSessions"),
      (snap) => {
        const rows = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        rows.sort((a, b) => {
          if (a.status === "LIVE" && b.status !== "LIVE") return -1;
          if (b.status === "LIVE" && a.status !== "LIVE") return 1;
          return (b.startedAtMillis || 0) - (a.startedAtMillis || 0);
        });
        state.liveSessions = rows;
        const liveCount = rows.filter((s) => s.status === "LIVE").length;
        els.liveBadge.classList.toggle("hidden", liveCount === 0);
        els.liveBadge.textContent = liveCount > 1 ? `${liveCount} LIVE` : "LIVE";
        if (!state.selectedSessionId && rows.length > 0) {
          selectSession(rows[0].id, false);
        }
        render();
      },
      () => {}
    )
  );

  state.unsubs.push(
    onSnapshot(
      collection(db, "liveClassNotes"),
      (snap) => {
        const rows = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        rows.sort((a, b) => (b.updatedAt?.toMillis?.() || 0) - (a.updatedAt?.toMillis?.() || 0));
        state.liveClassNotes = rows;
        render();
      },
      () => {}
    )
  );

  state.unsubs.push(
    onSnapshot(
      collection(db, "batchNotifications"),
      (snap) => {
        const rows = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        rows.sort((a, b) => (b.createdAt?.toMillis?.() || 0) - (a.createdAt?.toMillis?.() || 0));
        state.batchNotifications = rows;
        render();
      },
      () => {}
    )
  );

  state.unsubs.push(
    onSnapshot(
      collection(db, "customQuizzes"),
      (snap) => {
        state.quizzes = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      },
      () => {}
    )
  );

  state.unsubs.push(
    onSnapshot(
      collection(db, "users", user.uid, "quizAttempts"),
      (snap) => {
        const rows = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        rows.sort((a, b) => (b.createdAt?.toMillis?.() || 0) - (a.createdAt?.toMillis?.() || 0));
        state.quizAttempts = rows;
        render();
      },
      () => {}
    )
  );

  state.unsubs.push(
    onSnapshot(
      collection(db, "users", user.uid, "studyNotes"),
      (snap) => {
        const rows = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        rows.sort((a, b) => (b.updatedAt?.toMillis?.() || 0) - (a.updatedAt?.toMillis?.() || 0));
        state.studyNotes = rows;
        render();
      },
      () => {}
    )
  );

  state.unsubs.push(
    onSnapshot(
      query(collection(db, "supportTickets"), where("studentUid", "==", user.uid)),
      (snap) => {
        const rows = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        rows.sort((a, b) => (b.updatedAt?.toMillis?.() || 0) - (a.updatedAt?.toMillis?.() || 0));
        state.supportTickets = rows;
        render();
      },
      () => {}
    )
  );

  getDoc(doc(db, "appConfig", "helpline"))
    .then((snap) => {
      state.helpline = snap.exists() ? snap.data() : null;
      render();
    })
    .catch(() => {});

  // Own student directory record & global deletion flag (live 2-way sync with Android)
  state.unsubs.push(
    onSnapshot(
      doc(db, "studentRecords", user.uid),
      (snap) => {
        state.myStudentRecord = snap.exists() ? snap.data() : null;
        render();
      },
      () => {}
    )
  );
  state.unsubs.push(
    onSnapshot(
      doc(db, "deletedStudentAccounts", `ALL__${user.uid}`),
      (snap) => {
        state.myDeletedGlobal = snap.exists() ? snap.data() : null;
        render();
      },
      () => {}
    )
  );

  // Role-scoped listeners (strictly matching firestore.rules allow list queries)
  const emailLower = (user.email || "").trim().toLowerCase();

  if (state.isMasterAdmin) {
    state.unsubs.push(
      onSnapshot(collection(db, "roleGrants"), (snap) => {
        state.roleGrants = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      }, () => {})
    );
    state.unsubs.push(
      onSnapshot(collection(db, "studentRecords"), (snap) => {
        state.allStudentRecords = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      }, () => {})
    );
    state.unsubs.push(
      onSnapshot(collection(db, "supportTickets"), (snap) => {
        const rows = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        rows.sort((a, b) => (b.updatedAt?.toMillis?.() || 0) - (a.updatedAt?.toMillis?.() || 0));
        state.allSupportTickets = rows;
        render();
      }, () => {})
    );
    state.unsubs.push(
      onSnapshot(collection(db, "coupons"), (snap) => {
        state.coupons = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      }, () => {})
    );
    state.unsubs.push(
      onSnapshot(collection(db, "managerActivityLogs"), (snap) => {
        const rows = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        rows.sort((a, b) => (b.createdAt?.toMillis?.() || 0) - (a.createdAt?.toMillis?.() || 0));
        state.managerLogs = rows;
        render();
      }, () => {})
    );
    state.unsubs.push(
      onSnapshot(collection(db, "deletedStudentAccounts"), (snap) => {
        state.deletedAccounts = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      }, () => {})
    );
    state.unsubs.push(
      onSnapshot(collection(db, "batchTeamAssignments"), (snap) => {
        state.batchTeam = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      }, () => {})
    );
    state.unsubs.push(
      onSnapshot(collection(db, "batchStudentRecords"), (snap) => {
        state.batchStudentRecords = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      }, () => {})
    );
    getDoc(doc(db, "appConfig", "gateway"))
      .then((snap) => {
        state.gatewayConfig = snap.exists() ? snap.data() : null;
        render();
      })
      .catch(() => {});
  } else {
    if (state.isStaff && emailLower) {
      state.unsubs.push(
        onSnapshot(
          query(collection(db, "staffSupportTickets"), where("authorizedStaffEmails", "array-contains", emailLower)),
          (snap) => {
            const rows = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
            rows.sort((a, b) => (b.updatedAt?.toMillis?.() || 0) - (a.updatedAt?.toMillis?.() || 0));
            state.staffSupportTickets = rows;
            render();
          },
          () => {}
        )
      );
      state.unsubs.push(
        onSnapshot(
          query(collection(db, "staffStudentRecords"), where("authorizedStaffEmails", "array-contains", emailLower)),
          (snap) => {
            state.staffStudentRecords = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
            render();
          },
          () => {}
        )
      );
    }
    if (state.isBatchManager && emailLower) {
      state.unsubs.push(
        onSnapshot(
          query(collection(db, "batchTeamAssignments"), where("managerEmail", "==", emailLower)),
          (snap) => {
            state.batchTeam = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
            render();
          },
          () => {}
        )
      );
      state.unsubs.push(
        onSnapshot(
          query(collection(db, "batchStudentRecords"), where("batchManagerEmail", "==", emailLower)),
          (snap) => {
            state.batchStudentRecords = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
            render();
          },
          () => {}
        )
      );
    } else if (state.isStudentDataViewer && emailLower) {
      state.unsubs.push(
        onSnapshot(
          query(collection(db, "batchStudentRecords"), where("authorizedViewerEmails", "array-contains", emailLower)),
          (snap) => {
            state.batchStudentRecords = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
            render();
          },
          () => {}
        )
      );
    }
  }

  if (state.isMasterAdmin || state.isTeacher) {
    state.unsubs.push(
      onSnapshot(collection(db, "livePolls"), (snap) => {
        state.allPolls = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      }, () => {})
    );
  }
}

async function syncMyStudentRecord(overrides = {}) {
  const user = state.user;
  if (!user) return;
  try {
    const ref = doc(db, "studentRecords", user.uid);
    const snap = await getDoc(ref);
    const existing = snap.exists() ? snap.data() : (state.myStudentRecord || {});
    const displayName = String(overrides.displayName ?? state.profile?.displayName ?? user.displayName ?? existing.displayName ?? "Student").trim().slice(0, 80) || "Student";
    const phoneNumber = String(overrides.phoneNumber ?? existing.phoneNumber ?? "").trim().slice(0, 24);
    const address = String(overrides.address ?? existing.address ?? "").trim().slice(0, 240);
    const examGoal = ["IIT_JEE", "NEET", "UPSC", "BOARDS_10", "BOARDS_12"].includes(overrides.examGoal ?? state.profile?.examGoal)
      ? (overrides.examGoal ?? state.profile?.examGoal)
      : "IIT_JEE";
    const enrolledBatches = state.enrollments.map((e) => String(e.batchTitle || e.batchId || "")).filter(Boolean).slice(0, 10);
    const enrolledBatchIds = state.enrollments.map((e) => String(e.batchId || "")).filter(Boolean).slice(0, 10);
    const batchRollNumbers = state.enrollments
      .filter((e) => e.rollNumber)
      .map((e) => `${e.batchId}|${e.batchTitle || e.batchId}|${e.rollNumber}`.slice(0, 180))
      .slice(0, 10);
    const latestAttempt = state.quizAttempts[0];
    const totalCorrect = state.quizAttempts.reduce((acc, a) => acc + Number(a.correctCount || 0), 0);
    const totalQuestions = state.quizAttempts.reduce((acc, a) => acc + Number(a.totalQuestions || 0), 0);

    const payload = {
      email: String(user.email || "").trim().toLowerCase().slice(0, 160),
      displayName,
      phoneNumber,
      address,
      examGoal,
      enrolledBatches,
      enrolledBatchIds,
      batchRollNumbers,
      enrolledBatchCount: Math.min(20, state.enrollments.length),
      completedLectures: Math.min(10000, Number(existing.completedLectures || 0)),
      totalWatchSeconds: Math.min(10000000, Number(existing.totalWatchSeconds || 0)),
      testsAttempted: Math.min(10000, Number(overrides.testsAttempted ?? state.quizAttempts.length)),
      latestTestTitle: String(overrides.latestTestTitle ?? latestAttempt?.quizTitle ?? existing.latestTestTitle ?? "").slice(0, 120),
      latestTestScore: String(overrides.latestTestScore ?? (latestAttempt ? `${latestAttempt.score}/${latestAttempt.maxScore}` : (existing.latestTestScore || ""))).slice(0, 60),
      totalCorrectAnswers: Math.min(1000000, Number(overrides.totalCorrectAnswers ?? totalCorrect)),
      totalQuestionsAttempted: Math.min(1000000, Number(overrides.totalQuestionsAttempted ?? totalQuestions)),
      totalStudyNotes: Math.min(10000, Number(overrides.totalStudyNotes ?? state.studyNotes.length)),
      updatedAt: serverTimestamp(),
    };
    if (snap.exists()) {
      await updateDoc(ref, payload);
    } else {
      await setDoc(ref, {
        userId: user.uid,
        ...payload,
        createdAt: serverTimestamp(),
      });
    }
  } catch (err) {
    console.warn("Student record sync warning:", err);
  }
}

function attachPublicFeedbackListener() {
  if (state.feedbackUnsub) return;
  state.feedbackUnsub = onSnapshot(
    collection(db, "websiteFeedback"),
    (snap) => {
      const rows = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      rows.sort((a, b) => {
        const ta = a.createdAt?.toMillis?.() ?? Number.MAX_SAFE_INTEGER;
        const tb = b.createdAt?.toMillis?.() ?? Number.MAX_SAFE_INTEGER;
        return tb - ta;
      });
      state.feedback = rows;
      state.feedbackLoaded = true;
      state.feedbackError = "";
      if (state.route === "feedback") {
        // Update stats/list containers in place so typing in the feedback form isn't interrupted
        if (document.getElementById("feedbackListWrap")) {
          updateFeedbackDynamicSections();
        } else {
          render();
        }
      }
    },
    (err) => {
      console.warn("Feedback listener error:", err);
      state.feedbackLoaded = true;
      state.feedbackError = "Could not load feedback right now. Please refresh or check your connection.";
      if (state.route === "feedback") {
        if (document.getElementById("feedbackListWrap")) {
          updateFeedbackDynamicSections();
        } else {
          render();
        }
      }
    }
  );
}

function attachPublicLegalListeners() {
  if (state.legalUnsubs.length > 0) return;
  ["privacyPolicy", "termsAndConditions"].forEach((pageId) => {
    state.legalUnsubs.push(
      onSnapshot(
        doc(db, "legalPages", pageId),
        (snap) => {
          state.legalPages[pageId] = snap.exists() ? snap.data() : null;
          const activeRoute = pageId === "privacyPolicy" ? "privacy" : "terms";
          // Avoid overwriting Admin's in-progress draft inside the editor
          if (state.route === activeRoute && state.legalEditing !== pageId) {
            render();
          }
        },
        () => {}
      )
    );
  });
}

function selectSession(sessionId, shouldRender = true) {
  if (state.selectedSessionId === sessionId && state.sessionUnsubs.length > 0) {
    if (shouldRender) render();
    return;
  }
  state.selectedSessionId = sessionId;
  state.liveChatMessages = [];
  state.livePolls = [];
  state.livePollVotes = [];
  clearUnsubs(state.sessionUnsubs);

  if (!sessionId || !state.user) {
    if (shouldRender) render();
    return;
  }

  state.sessionUnsubs.push(
    onSnapshot(
      query(collection(db, "liveChatMessages"), where("sessionId", "==", sessionId)),
      (snap) => {
        const rows = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        rows.sort((a, b) => (a.createdAtMillis || 0) - (b.createdAtMillis || 0));
        state.liveChatMessages = rows;
        render();
        const list = document.getElementById("chatScrollList");
        if (list) list.scrollTop = list.scrollHeight;
      },
      () => {}
    )
  );

  state.sessionUnsubs.push(
    onSnapshot(
      query(collection(db, "livePolls"), where("sessionId", "==", sessionId)),
      (snap) => {
        state.livePolls = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      },
      () => {}
    )
  );

  state.sessionUnsubs.push(
    onSnapshot(
      query(collection(db, "livePollVotes"), where("sessionId", "==", sessionId)),
      (snap) => {
        state.livePollVotes = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      },
      () => {}
    )
  );

  if (shouldRender) render();
}

function activeCourses() {
  return state.courses.filter((c) => !state.archivedIds.has(c.id));
}

function enrolledIdSet() {
  return new Set(state.enrollments.map((e) => e.batchId));
}

function isFreePrice(priceTag) {
  const s = String(priceTag ?? "").trim().toLowerCase();
  if (!s) return true;
  if (s.includes("free")) return true;
  const digits = s.replace(/[^0-9.]/g, "");
  return digits === "" || Number(digits) === 0;
}

// ---------------- Rendering ----------------

function myVisibleNotifications() {
  const enrolledSet = enrolledIdSet();
  return state.batchNotifications.filter(
    (n) => state.isMasterAdmin || state.isStaff || state.isBatchManager || enrolledSet.has(n.batchId)
  );
}

function openNotificationsModal() {
  const items = myVisibleNotifications().slice(0, 30);
  openModal(`
    <div class="modal-card" style="max-width:600px;">
      <div class="modal-head">
        <h3 style="margin:0;font-size:20px;font-weight:800;">Notifications (${items.length})</h3>
        <button class="modal-close" type="button" id="closeModalBtn" aria-label="Close">&times;</button>
      </div>
      ${items.length === 0 ? `
        <div class="empty" style="padding:26px;">
          <div class="empty-icon">&#128276;</div>
          <h4>No announcements yet</h4>
          <p>Class updates, test alerts, and schedule notices for your enrolled batches appear here.</p>
        </div>
      ` : items.map((n) => `
        <div class="alert" style="margin-bottom:10px;">
          <div style="display:flex;justify-content:space-between;gap:8px;align-items:center;margin-bottom:4px;">
            <strong>${esc(n.title)}</strong>
            <span class="badge ok">${esc(n.category || "NOTICE")}</span>
          </div>
          <div class="row-sub" style="margin-bottom:6px;">${esc(n.batchTitle || "Batch")} &bull; ${esc(formatDate(n.createdAt))}</div>
          <div style="white-space:pre-wrap;">${esc(n.message || "")}</div>
        </div>
      `).join("")}
    </div>
  `);
  document.getElementById("closeModalBtn")?.addEventListener("click", closeModal);
}

function renderTopbar() {
  const titleMap = {
    explore: "Explore",
    batches: "Batches",
    live: "Live & Lectures",
    tests: "Tests & DPPs",
    notes: "Study Notes",
    feedback: "Feedback & Reviews",
    privacy: "Privacy Policy",
    terms: "Terms & Conditions",
    profile: "Profile & Support",
    admin: "Master Admin Console",
    teacher: "Teacher Studio",
    staff: "Staff Desk",
    manager: "Batch Manager Console",
    studentdata: "Student Data Viewer",
  };
  if (HASH_ROUTES.has(state.route)) {
    els.pageTitle.textContent = titleMap[state.route] || "Explore";
  } else {
    els.pageTitle.textContent = state.user ? (titleMap[state.route] || "Explore") : "Welcome";
  }

  if (!state.user) {
    els.topbarRight.innerHTML = `
      <button class="btn btn-primary btn-sm" type="button" id="topbarSignInBtn">Sign In</button>
      <a class="btn btn-secondary btn-sm" href="${PLAY_STORE_URL}" target="_blank" rel="noopener noreferrer">&#9654; Play Store</a>
    `;
    document.getElementById("topbarSignInBtn")?.addEventListener("click", handleSignIn);
    return;
  }

  const displayName = state.profile?.displayName || state.user.displayName || state.user.email || "Student";
  const initial = displayName.trim().charAt(0).toUpperCase() || "S";
  const photo = safeUrl(state.user.photoURL);
  const notifCount = myVisibleNotifications().length;
  els.topbarRight.innerHTML = `
    <button class="notif-btn" type="button" id="notifBellBtn" aria-label="Notifications">
      &#128276;
      ${notifCount > 0 ? `<span class="notif-dot">${notifCount > 99 ? "99+" : notifCount}</span>` : ""}
    </button>
    <span class="badge neutral">${esc(state.roleLabel)}</span>
    <button class="user-pill" type="button" id="topbarProfileBtn">
      ${photo ? `<img class="avatar" src="${esc(photo)}" alt="" referrerpolicy="no-referrer" />` : `<span class="avatar">${esc(initial)}</span>`}
      <span class="user-name-text">${esc(displayName)}</span>
    </button>
  `;
  document.getElementById("topbarProfileBtn")?.addEventListener("click", () => navigate("profile"));
  document.getElementById("notifBellBtn")?.addEventListener("click", openNotificationsModal);
}

function renderAuthScreen() {
  return `
    <div class="auth-stage">
      <div class="auth-hero">
        <div class="auth-logo-wrap">
          <img src="./assets/kolistefre_logo.png" alt="Kolistefre AI School" />
        </div>
        <div class="hero-eyebrow">Official Desktop Web Portal</div>
        <h2 style="margin:0 0 10px;font-size:28px;font-weight:800;">Study on Your Laptop &amp; PC</h2>
        <p style="margin:0;color:rgba(245,250,243,0.88);line-height:1.6;">
          The same Kolistefre AI School classroom you use on Android — synced live with Google Sign-In and Cloud Firestore.
        </p>
        <ul class="auth-checklist">
          <li><span>&#9989;</span> Attend Zoom live classes &amp; interactive live chat/polls</li>
          <li><span>&#9989;</span> Watch recorded video &amp; MP3 audio lectures anytime</li>
          <li><span>&#9989;</span> Attempt Tests &amp; DPPs and sync your study notes</li>
          <li><span>&#9989;</span> Always-accessible Privacy Policy &amp; Account Deletion controls</li>
        </ul>
      </div>

      <div class="auth-panel">
        <div class="badge ok" style="align-self:flex-start;">Live on Google Play</div>
        <h2>Welcome to Kolistefre AI School</h2>
        <p>Sign in with your Google Account to open your batches, live classes, recorded lectures, tests, and notes right inside your browser.</p>

        ${state.authError ? `<div class="alert error">${esc(state.authError)}</div>` : ""}

        <button class="google-btn" id="googleSignInBtn" type="button">
          <span class="g-badge">G</span>
          <span>Sign in with Google</span>
        </button>

        <a class="btn btn-secondary" style="width:100%;" href="${PLAY_STORE_URL}" target="_blank" rel="noopener noreferrer">
          &#9654; Download Android App on Google Play
        </a>

        <div class="auth-links">
          <button class="btn btn-outline btn-sm" type="button" data-nav="feedback">&#11088; Read &amp; Give Feedback</button>
          <button class="btn btn-outline btn-sm" type="button" data-nav="privacy">&#128274; Privacy Policy</button>
          <button class="btn btn-outline btn-sm" type="button" data-nav="terms">&#128196; Terms &amp; Conditions</button>
          <a class="btn btn-outline btn-sm" style="color:var(--danger);" href="./delete-account.html">&#128465; Delete Account</a>
          <a class="btn btn-outline btn-sm" href="mailto:${SUPPORT_EMAIL}">&#9993; Support</a>
        </div>
      </div>
    </div>
  `;
}

function renderExplore() {
  const courses = activeCourses();
  const enrolledSet = enrolledIdSet();
  const liveNow = state.liveSessions.filter((s) => s.status === "LIVE");
  const trending = courses.filter((c) => c.isTrending).slice(0, 6);
  const featured = trending.length ? trending : courses.slice(0, 6);

  return `
    <section class="hero">
      <div>
        <div class="hero-eyebrow">Kolistefre AI School &bull; Desktop Portal</div>
        <h2>Learn &bull; Build &bull; Grow</h2>
        <p>Attend live Zoom classes, watch recorded video and MP3 lectures, attempt DPPs &amp; tests, and manage your study notes — all synced with your Android app.</p>
        <div class="hero-actions">
          <button class="btn btn-primary" type="button" data-nav="live">&#128249; Open Live &amp; Lectures</button>
          <button class="btn btn-outline" style="background:rgba(255,255,255,0.12);color:#fff;border-color:rgba(255,255,255,0.3);" type="button" data-nav="batches">&#128218; Browse Batches</button>
          <a class="btn btn-outline" style="background:#fff;color:#0e150f;" href="${PLAY_STORE_URL}" target="_blank" rel="noopener noreferrer">&#9654; Get Android App</a>
        </div>
      </div>
      <div class="hero-logo-card">
        <img src="./assets/kolistefre_logo.png" alt="Kolistefre AI School" />
      </div>
    </section>

    <div class="grid-stats">
      <div class="stat-card">
        <div class="stat-val">${courses.length}</div>
        <div class="stat-label">Active Batches</div>
      </div>
      <div class="stat-card">
        <div class="stat-val">${state.enrollments.length}</div>
        <div class="stat-label">My Enrolled Batches</div>
      </div>
      <div class="stat-card">
        <div class="stat-val">${liveNow.length}</div>
        <div class="stat-label">Live Classes Now</div>
      </div>
      <div class="stat-card">
        <div class="stat-val">${state.studyNotes.length}</div>
        <div class="stat-label">Saved Study Notes</div>
      </div>
    </div>

    ${liveNow.length > 0 ? `
      <div class="section-head">
        <h3>&#128308; Live Right Now</h3>
        <button class="btn btn-outline btn-sm" type="button" data-nav="live">View All</button>
      </div>
      <div class="grid-2">
        ${liveNow.map((s) => renderSessionBannerCard(s, enrolledSet)).join("")}
      </div>
    ` : ""}

    <div class="section-head">
      <h3>Featured Batches</h3>
      <button class="btn btn-outline btn-sm" type="button" data-nav="batches">View All Batches</button>
    </div>
    ${featured.length === 0 ? `
      <div class="empty">
        <div class="empty-icon">&#128218;</div>
        <h4>No batches published yet</h4>
        <p>Once Admin or Staff publishes a batch in Kolistefre AI School, it will appear here automatically.</p>
      </div>
    ` : `
      <div class="grid-3">
        ${featured.map((c) => renderCourseCard(c, enrolledSet.has(c.id))).join("")}
      </div>
    `}
  `;
}

function renderSessionBannerCard(session, enrolledSet) {
  const isZoom = isZoomUrl(session.videoUrl);
  const canJoin = enrolledSet.has(session.batchId) || state.isTeacherOrAdmin;
  const isBlocked = state.blockedBatchIds.has(session.batchId) && !state.isTeacherOrAdmin;
  const meetingId = isZoom ? extractZoomMeetingId(session.videoUrl) : "";

  return `
    <div class="card">
      <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;margin-bottom:10px;">
        <span class="badge ${isZoom ? "zoom" : "live"}">${isZoom ? "ZOOM LIVE" : "LIVE NOW"}</span>
        <span class="badge neutral">${esc(session.subject || "Class")}</span>
        ${isBlocked ? `<span class="badge live">BLOCKED</span>` : ""}
      </div>
      <h4 class="card-title">${esc(session.title)}</h4>
      <p class="card-sub">${esc(session.batchTitle)} &bull; ${esc(session.teacherName)}${meetingId ? ` &bull; ID: <strong>${esc(meetingId)}</strong>` : ""}</p>
      <div style="display:flex;gap:10px;flex-wrap:wrap;margin-top:14px;">
        ${canJoin && !isBlocked ? `
          <button class="btn ${isZoom ? "btn-zoom" : "btn-primary"} btn-sm" type="button" data-open-session="${esc(session.id)}">
            ${isZoom ? "Open Zoom Class" : "Join Live Classroom"}
          </button>
        ` : `
          <button class="btn btn-outline btn-sm" type="button" data-open-course="${esc(session.batchId)}">
            ${isBlocked ? "Blocked in Batch" : "Enroll to Join"}
          </button>
        `}
      </div>
    </div>
  `;
}

function renderCourseCard(course, isEnrolled) {
  const cover = safeCoverUrl(course.coverImageUri);
  const isBlocked = state.blockedBatchIds.has(course.id) && !state.isTeacherOrAdmin;
  return `
    <article class="course-card">
      <div class="course-cover">
        ${cover ? `<img src="${esc(cover)}" alt="${esc(course.title)}" loading="lazy" />` : ""}
        <div class="course-cover-badges">
          <span class="badge" style="background:rgba(14,21,15,0.78);color:#fff;">${esc(examLabel(course.examGoalName))}</span>
          ${course.tagLabel ? `<span class="badge ok">${esc(course.tagLabel)}</span>` : ""}
        </div>
      </div>
      <div class="course-body">
        <h4 class="course-title">${esc(course.title)}</h4>
        <div class="course-meta">${esc(course.facultyName || "Faculty")} &bull; Starts ${esc(course.startDate || "Soon")}</div>
        <p class="card-sub" style="display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;">${esc(course.subtitle || course.subjectsCsv || "")}</p>
        <div class="course-price-row">
          <div>
            <span class="price">${esc(course.priceTag || "Free")}</span>
            ${course.originalPriceTag ? `<span class="orig-price">${esc(course.originalPriceTag)}</span>` : ""}
          </div>
          <button class="btn ${isEnrolled ? "btn-secondary" : "btn-primary"} btn-sm" type="button" data-open-course="${esc(course.id)}">
            ${isBlocked ? "Blocked" : isEnrolled ? "Open Batch" : "View Details"}
          </button>
        </div>
      </div>
    </article>
  `;
}

function renderBatches() {
  const courses = activeCourses();
  const enrolledSet = enrolledIdSet();
  const q = state.batchSearch.trim().toLowerCase();

  const filtered = courses.filter((c) => {
    if (state.batchFilter === "MY_BATCHES" && !enrolledSet.has(c.id)) return false;
    if (state.batchFilter !== "ALL" && state.batchFilter !== "MY_BATCHES" && c.examGoalName !== state.batchFilter) {
      return false;
    }
    if (!q) return true;
    return [c.title, c.subtitle, c.subjectsCsv, c.facultyName, c.examGoalName]
      .join(" ")
      .toLowerCase()
      .includes(q);
  });

  const filters = [
    { key: "ALL", label: "All Batches" },
    { key: "MY_BATCHES", label: `My Batches (${state.enrollments.length})` },
    ...EXAM_GOALS.filter((g) => g.key !== "ALL"),
  ];

  return `
    <div class="search-bar">
      <input class="input" id="batchSearchInput" type="search" placeholder="Search batches by name, subject, or faculty..." value="${esc(state.batchSearch)}" />
    </div>
    <div class="chip-row">
      ${filters
        .map(
          (f) => `<button class="chip ${state.batchFilter === f.key ? "active" : ""}" type="button" data-batch-filter="${esc(f.key)}">${esc(f.label)}</button>`
        )
        .join("")}
    </div>
    ${filtered.length === 0 ? `
      <div class="empty">
        <div class="empty-icon">&#128269;</div>
        <h4>No matching batches found</h4>
        <p>Try clearing your search or choosing another exam goal filter.</p>
      </div>
    ` : `
      <div class="grid-3">
        ${filtered.map((c) => renderCourseCard(c, enrolledSet.has(c.id))).join("")}
      </div>
    `}
  `;
}

function renderLive() {
  const enrolledSet = enrolledIdSet();
  const sessions = state.liveSessions;
  const active = sessions.find((s) => s.id === state.selectedSessionId) || sessions[0] || null;

  if (!active) {
    return `
      <div class="empty">
        <div class="empty-icon">&#128249;</div>
        <h4>No live classes or recordings yet</h4>
        <p>When teachers start a Zoom live class or upload a recorded video/MP3 lecture, it will appear right here.</p>
      </div>
    `;
  }

  const canAccess = enrolledSet.has(active.batchId) || state.isTeacherOrAdmin;
  const isBlocked = state.blockedBatchIds.has(active.batchId) && !state.isTeacherOrAdmin;
  const mediaUrl = safeUrl(active.videoUrl);
  const zoom = isZoomUrl(mediaUrl);
  const audio = isAudioUrl(mediaUrl);
  const blockedYt = isYouTubeUrl(mediaUrl);
  const meetingId = zoom ? extractZoomMeetingId(mediaUrl) : "";
  const passcode = zoom ? extractZoomPasscode(mediaUrl) : "";
  const cleanTitle = String(active.title || "").replace(/^Recorded Live:\s*/i, "");

  return `
    <div class="live-split">
      <div>
        <div class="card" style="margin-bottom:16px;">
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin-bottom:10px;">
            <span class="badge ${active.status === "LIVE" ? (zoom ? "zoom" : "live") : "neutral"}">
              ${active.status === "LIVE" ? (zoom ? "ZOOM LIVE" : "LIVE NOW") : audio ? "MP3 AUDIO" : "RECORDED"}
            </span>
            <span class="badge neutral">${esc(active.subject || "Class")}</span>
            <span class="badge neutral">${esc(active.batchTitle || "Batch")}</span>
          </div>
          <h2 style="margin:0 0 6px;font-size:22px;font-weight:800;">${esc(cleanTitle)}</h2>
          <p class="card-sub" style="margin-bottom:14px;">Teacher: <strong>${esc(active.teacherName || "Faculty")}</strong></p>

          ${!canAccess ? `
            <div class="alert info">
              This class belongs to <strong>${esc(active.batchTitle)}</strong>. Enroll in this batch to join the live stream, Zoom session, and chat.
              <div style="margin-top:10px;">
                <button class="btn btn-primary btn-sm" type="button" data-open-course="${esc(active.batchId)}">View &amp; Enroll in Batch</button>
              </div>
            </div>
          ` : isBlocked ? `
            <div class="alert error">You are currently blocked from this batch by the Admin or Batch Manager.</div>
          ` : blockedYt ? `
            <div class="alert error">YouTube links are disabled in Kolistefre AI School. Please ask the teacher to provide a Zoom meeting link or direct HTTPS video/MP3 file.</div>
          ` : zoom ? `
            <div class="zoom-stage">
              <div style="font-size:12px;font-weight:800;letter-spacing:0.06em;text-transform:uppercase;opacity:0.9;">Zoom Live Classroom</div>
              <div style="font-size:22px;font-weight:800;">${esc(cleanTitle)}</div>
              <div class="zoom-meta-box">
                ${meetingId ? `<div><span style="opacity:0.75;">Meeting ID:</span> <strong>${esc(meetingId)}</strong></div>` : ""}
                ${passcode ? `<div><span style="opacity:0.75;">Passcode:</span> <strong>${esc(passcode)}</strong></div>` : ""}
              </div>
              <div style="display:flex;flex-wrap:wrap;gap:10px;">
                <a class="btn btn-zoom" style="background:#fff;color:#0b223d;" href="${esc(mediaUrl)}" target="_blank" rel="noopener noreferrer">
                  &#128249; ${state.isTeacherOrAdmin ? "Open Zoom Host" : "Join Zoom Class"}
                </a>
                ${meetingId ? `<button class="btn btn-outline btn-sm" style="background:rgba(255,255,255,0.16);color:#fff;border-color:rgba(255,255,255,0.35);" type="button" data-copy="${esc(meetingId)}" data-copy-label="Meeting ID">Copy ID</button>` : ""}
                <button class="btn btn-outline btn-sm" style="background:rgba(255,255,255,0.16);color:#fff;border-color:rgba(255,255,255,0.35);" type="button" data-copy="${esc(mediaUrl)}" data-copy-label="Zoom link">Copy Link</button>
              </div>
            </div>
          ` : mediaUrl && audio ? `
            <div class="audio-stage">
              <div style="font-size:44px;" aria-hidden="true">&#127911;</div>
              <div style="font-weight:800;font-size:18px;">MP3 Audio Lecture</div>
              <div style="font-size:13px;opacity:0.8;">${esc(cleanTitle)}</div>
              <audio controls preload="metadata" src="${esc(mediaUrl)}"></audio>
            </div>
          ` : mediaUrl ? `
            <div class="video-stage">
              <video controls preload="metadata" playsinline src="${esc(mediaUrl)}"></video>
            </div>
          ` : `
            <div class="alert">No video or Zoom link has been attached to this session yet. Use the board notes, live polls, and chat beside this panel.</div>
          `}

          ${(active.boardNote || active.boardFormula) ? `
            <div class="alert" style="margin-top:14px;margin-bottom:0;">
              <div style="font-weight:800;margin-bottom:4px;">&#128204; Class Board Notes</div>
              ${active.boardFormula ? `<div style="font-family:monospace;padding:6px 10px;background:var(--surface);border-radius:8px;margin-bottom:6px;border:1px solid var(--outline-soft);">${esc(active.boardFormula)}</div>` : ""}
              ${active.boardNote ? `<div>${esc(active.boardNote)}</div>` : ""}
            </div>
          ` : ""}
        </div>

        ${canAccess && !isBlocked && state.livePolls.length > 0 ? renderPollsBlock() : ""}
      </div>

      <div class="chat-box">
        <div class="chat-head">
          <span>Live Class Chat (${state.liveChatMessages.length})</span>
          <span class="badge neutral">${active.status === "LIVE" ? "Real-time" : "Replay"}</span>
        </div>
        <div class="chat-list" id="chatScrollList">
          ${state.liveChatMessages.length === 0 ? `
            <div class="empty" style="padding:24px 12px;border:none;">
              <div class="empty-icon">&#128172;</div>
              <h4>No messages yet</h4>
              <p>Ask a doubt or join the class conversation below.</p>
            </div>
          ` : state.liveChatMessages
            .map((m) => {
              const isTeacher = String(m.senderRole || "").toUpperCase() === "TEACHER";
              return `
                <div class="chat-msg ${isTeacher ? "teacher" : ""}">
                  <div class="chat-msg-top">
                    <span>${esc(m.senderName || "Student")}</span>
                    ${isTeacher ? `<span class="badge ok">Teacher</span>` : ""}
                    ${m.doubt ? `<span class="badge live">Doubt</span>` : ""}
                    <span style="margin-left:auto;font-weight:500;color:var(--ink-muted);">${esc(formatTime(m.createdAtMillis))}</span>
                    ${state.isMasterAdmin ? `<button class="btn btn-outline btn-sm" style="padding:2px 7px;font-size:11px;color:var(--danger);" type="button" data-delete-chat="${esc(m.id)}" aria-label="Delete message">&times;</button>` : ""}
                  </div>
                  <div>${esc(m.message)}</div>
                </div>
              `;
            })
            .join("")}
        </div>
        ${canAccess && !isBlocked ? `
          <form class="chat-form" id="chatForm">
            <label style="display:flex;align-items:center;gap:6px;font-size:12px;color:var(--ink-secondary);font-weight:600;">
              <input type="checkbox" id="chatDoubtToggle" /> Mark as Doubt
            </label>
            <div class="chat-input-row">
              <input class="input" id="chatInput" type="text" maxlength="750" placeholder="Type a message or doubt..." required />
              <button class="btn btn-primary btn-sm" type="submit">Send</button>
            </div>
          </form>
        ` : `
          <div class="chat-form" style="font-size:12.5px;color:var(--ink-muted);text-align:center;">
            ${isBlocked ? "Chat disabled (blocked from batch)." : "Enroll in this batch to participate in live chat."}
          </div>
        `}
      </div>
    </div>

    <div class="section-head">
      <h3>All Live Sessions &amp; Recorded Lectures (${sessions.length})</h3>
    </div>
    <div>
      ${sessions
        .map((s) => {
          const z = isZoomUrl(s.videoUrl);
          const a = isAudioUrl(s.videoUrl);
          const isActive = s.id === active.id;
          return `
            <div class="row-item" style="${isActive ? "border-color:var(--primary);background:var(--primary-container);" : ""}">
              <div class="row-item-main">
                <div class="row-title">${esc(String(s.title || "").replace(/^Recorded Live:\s*/i, ""))}</div>
                <div class="row-sub">${esc(s.batchTitle)} &bull; ${esc(s.subject)} &bull; ${esc(s.teacherName)} &bull; ${esc(formatDate(s.startedAtMillis))}</div>
              </div>
              <span class="badge ${s.status === "LIVE" ? (z ? "zoom" : "live") : a ? "audio" : "neutral"}">
                ${s.status === "LIVE" ? (z ? "ZOOM" : "LIVE") : a ? "MP3" : "REC"}
              </span>
              <button class="btn ${isActive ? "btn-primary" : "btn-outline"} btn-sm" type="button" data-open-session="${esc(s.id)}">
                ${isActive ? "Viewing" : "Open"}
              </button>
            </div>
          `;
        })
        .join("")}
    </div>
  `;
}

function renderPollsBlock() {
  return state.livePolls
    .map((poll) => {
      const votes = state.livePollVotes.filter((v) => v.pollId === poll.id);
      const myVote = votes.find((v) => v.voterUid === state.user.uid);
      const total = votes.length;
      const options = Array.isArray(poll.options) ? poll.options : [];
      return `
        <div class="card" style="margin-bottom:14px;">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:8px;">
            <span class="badge ${poll.active ? "ok" : "neutral"}">${poll.active ? "Live Poll" : "Poll Closed"}</span>
            <span style="font-size:12px;color:var(--ink-muted);">${total} vote${total === 1 ? "" : "s"}</span>
          </div>
          <div style="font-weight:800;margin-bottom:10px;">${esc(poll.question)}</div>
          ${options
            .map((opt, idx) => {
              const count = votes.filter((v) => v.selectedOptionIndex === idx).length;
              const pct = total > 0 ? Math.round((count / total) * 100) : 0;
              const chosen = myVote && myVote.selectedOptionIndex === idx;
              return `
                <button
                  class="quiz-option ${chosen ? "selected" : ""}"
                  type="button"
                  data-vote-poll="${esc(poll.id)}"
                  data-vote-session="${esc(poll.sessionId)}"
                  data-vote-batch="${esc(poll.batchId)}"
                  data-vote-idx="${idx}"
                  ${!poll.active || myVote ? "disabled" : ""}
                >
                  <div style="display:flex;justify-content:space-between;gap:10px;">
                    <span>${esc(opt)}</span>
                    ${myVote || !poll.active ? `<span>${pct}% (${count})</span>` : ""}
                  </div>
                </button>
              `;
            })
            .join("")}
        </div>
      `;
    })
    .join("");
}

function renderTests() {
  const enrolledSet = enrolledIdSet();
  const visibleQuizzes = state.quizzes.filter(
    (q) => q.universal || enrolledSet.has(q.targetBatchId) || state.isTeacherOrAdmin
  );

  return `
    <div class="section-head" style="margin-top:0;">
      <h3>Available Tests &amp; DPPs (${visibleQuizzes.length})</h3>
    </div>
    ${visibleQuizzes.length === 0 ? `
      <div class="empty">
        <div class="empty-icon">&#128221;</div>
        <h4>No tests published yet</h4>
        <p>When teachers publish universal or batch tests/DPPs, they will appear here for desktop practice.</p>
      </div>
    ` : `
      <div class="grid-2">
        ${visibleQuizzes
          .map((q) => {
            let qCount = 0;
            try {
              const parsed = JSON.parse(q.questionsJson || "[]");
              qCount = Array.isArray(parsed) ? parsed.length : 0;
            } catch {}
            return `
              <div class="card">
                <div style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:8px;">
                  <span class="badge">${esc(q.subject || "Test")}</span>
                  <span class="badge neutral">${esc(q.difficulty || "Standard")}</span>
                  <span class="badge ok">${q.universal ? "All Students" : esc(q.targetBatchTitle || "Batch")}</span>
                </div>
                <h4 class="card-title">${esc(q.title)}</h4>
                <p class="card-sub">${qCount} questions &bull; ${esc(q.durationMinutes)} mins &bull; +${esc(q.marksPerCorrect)} / -${esc(q.negativeMark)}</p>
                <div style="margin-top:14px;">
                  <button class="btn btn-primary btn-sm" type="button" data-start-quiz="${esc(q.id)}">Start Test</button>
                </div>
              </div>
            `;
          })
          .join("")}
      </div>
    `}

    <div class="section-head">
      <h3>My Recent Attempts (${state.quizAttempts.length})</h3>
    </div>
    ${state.quizAttempts.length === 0 ? `
      <div class="empty" style="padding:24px;">
        <p>Complete a test or DPP above to see your score history synced across Android &amp; Desktop.</p>
      </div>
    ` : state.quizAttempts
      .map(
        (a) => `
          <div class="row-item">
            <div class="row-item-main">
              <div class="row-title">${esc(a.quizTitle)}</div>
              <div class="row-sub">${esc(a.subject)} &bull; ${esc(a.correctCount)}/${esc(a.totalQuestions)} correct &bull; ${esc(formatDate(a.createdAt))}</div>
            </div>
            <span class="badge ok">${esc(a.score)} / ${esc(a.maxScore)}</span>
          </div>
        `
      )
      .join("")}
  `;
}

function renderNotes() {
  const enrolledSet = enrolledIdSet();
  const classNotes = state.liveClassNotes.filter(
    (n) => enrolledSet.has(n.batchId) || state.isTeacherOrAdmin
  );

  return `
    <div class="card" style="margin-bottom:20px;">
      <h3 class="card-title" style="margin-bottom:12px;">Add Personal Study Note / Doubt</h3>
      <form id="newNoteForm">
        <div class="grid-2">
          <div class="field">
            <label for="noteTitle">Title</label>
            <input class="input" id="noteTitle" type="text" maxlength="110" placeholder="e.g., Electrostatics Gauss Law" required />
          </div>
          <div class="field">
            <label for="noteSubject">Subject</label>
            <input class="input" id="noteSubject" type="text" maxlength="38" placeholder="Physics / Chemistry / Maths / Biology" value="General" required />
          </div>
        </div>
        <div class="field">
          <label for="noteContent">Formula, Revision Summary, or Doubt Details</label>
          <textarea class="textarea" id="noteContent" maxlength="1900" placeholder="Write your formula or doubt here..." required></textarea>
        </div>
        <button class="btn btn-primary" type="submit">Save Note to Cloud</button>
      </form>
    </div>

    <div class="section-head">
      <h3>My Synced Notes (${state.studyNotes.length})</h3>
    </div>
    ${state.studyNotes.length === 0 ? `
      <div class="empty" style="padding:26px;">
        <div class="empty-icon">&#128214;</div>
        <h4>No personal notes saved yet</h4>
        <p>Notes you add here automatically sync to your Kolistefre AI School Android app.</p>
      </div>
    ` : `
      <div class="grid-2">
        ${state.studyNotes
          .map(
            (n) => `
              <div class="card">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:8px;">
                  <span class="badge neutral">${esc(n.subject || "General")}</span>
                  <span class="badge ${n.resolved ? "ok" : "live"}">${n.resolved ? "Resolved" : "Open"}</span>
                </div>
                <h4 class="card-title">${esc(n.title)}</h4>
                <p class="card-sub" style="white-space:pre-wrap;margin-bottom:12px;">${esc(n.content)}</p>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                  <button class="btn btn-outline btn-sm" type="button" data-toggle-note="${esc(n.id)}">${n.resolved ? "Reopen" : "Mark Resolved"}</button>
                  <button class="btn btn-outline btn-sm" style="color:var(--danger);" type="button" data-delete-note="${esc(n.id)}">Delete</button>
                </div>
              </div>
            `
          )
          .join("")}
      </div>
    `}

    ${classNotes.length > 0 ? `
      <div class="section-head">
        <h3>Teacher Live Class Notes (${classNotes.length})</h3>
      </div>
      ${classNotes
        .map(
          (n) => `
            <div class="card" style="margin-bottom:12px;">
              <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:6px;">
                <span class="badge ok">${esc(n.batchTitle)}</span>
                <span class="badge neutral">${esc(n.subject)}</span>
              </div>
              <h4 class="card-title">${esc(n.noteTitle)}</h4>
              <p class="card-sub" style="white-space:pre-wrap;">${esc(n.noteContent)}</p>
              ${n.keyTakeaways ? `<div class="alert" style="margin-top:10px;margin-bottom:0;"><strong>Key Takeaways:</strong> ${esc(n.keyTakeaways)}</div>` : ""}
            </div>
          `
        )
        .join("")}
    ` : ""}
  `;
}

function renderProfile() {
  const displayName = state.profile?.displayName || state.user.displayName || "Student";
  const initial = displayName.trim().charAt(0).toUpperCase() || "S";
  const goal = state.profile?.examGoal || "IIT_JEE";
  const phoneNumber = state.myStudentRecord?.phoneNumber || "";
  const address = state.myStudentRecord?.address || "";
  const photo = safeUrl(state.user.photoURL);
  const isProtectedRole = state.isMasterAdmin || state.isStaff || state.isBatchManager;

  return `
    ${state.myDeletedGlobal && !isProtectedRole ? `
      <div class="alert error" style="margin-bottom:18px;">
        <strong>Account Flagged as Deleted:</strong> ${esc(state.myDeletedGlobal.reason || "Your student ID was marked deleted by Master Admin.")}
      </div>
    ` : ""}

    <div class="grid-2" style="align-items:start;">
      <div class="card">
        <div style="display:flex;align-items:center;gap:14px;margin-bottom:18px;">
          ${photo ? `<img class="avatar lg" src="${esc(photo)}" alt="" referrerpolicy="no-referrer" />` : `<div class="avatar lg">${esc(initial)}</div>`}
          <div>
            <h3 style="margin:0 0 4px;font-size:20px;font-weight:800;">${esc(displayName)}</h3>
            <div class="row-sub">${esc(state.user.email || "")}</div>
            <div style="margin-top:6px;display:flex;gap:6px;flex-wrap:wrap;">
              <span class="badge ok">${esc(state.roleLabel)}</span>
              <span class="badge neutral">${esc(examLabel(goal))}</span>
              ${isProtectedRole ? `<span class="badge zoom">Protected Account</span>` : ""}
            </div>
          </div>
        </div>

        <form id="profileForm">
          <div class="field">
            <label for="profileName">Display Name</label>
            <input class="input" id="profileName" type="text" maxlength="78" value="${esc(displayName)}" required />
          </div>
          <div class="grid-2">
            <div class="field">
              <label for="profilePhone">Phone Number (Synced with App)</label>
              <input class="input" id="profilePhone" type="tel" maxlength="24" value="${esc(phoneNumber)}" placeholder="+91 9876543210" />
            </div>
            <div class="field">
              <label for="profileGoal">Exam Target Preference</label>
              <select class="select" id="profileGoal">
                ${EXAM_GOALS.filter((g) => g.key !== "ALL")
                  .map((g) => `<option value="${g.key}" ${g.key === goal ? "selected" : ""}>${esc(g.label)}</option>`)
                  .join("")}
              </select>
            </div>
          </div>
          <div class="field">
            <label for="profileAddress">Address / City</label>
            <input class="input" id="profileAddress" type="text" maxlength="240" value="${esc(address)}" placeholder="City, State" />
          </div>
          <div style="display:flex;gap:10px;flex-wrap:wrap;margin-top:14px;">
            <button class="btn btn-primary" type="submit">Save Profile &amp; Sync</button>
            <button class="btn btn-outline" type="button" id="signOutBtn">Sign Out</button>
          </div>
        </form>

        ${state.enrollments.length > 0 ? `
          <div style="margin-top:18px;border-top:1px solid var(--outline-soft);padding-top:14px;">
            <h4 style="margin:0 0 8px;font-size:14px;">My Enrolled Batches &amp; Roll Numbers</h4>
            ${state.enrollments.map((en) => `
              <div class="row-item" style="padding:10px 12px;">
                <div class="row-item-main">
                  <div class="row-title" style="font-size:13.5px;">${esc(en.batchTitle || en.batchId)}</div>
                </div>
                ${en.rollNumber ? `<span class="badge neutral">Roll: ${esc(en.rollNumber)}</span>` : `<span class="badge ok">${esc(en.status || "ACTIVE")}</span>`}
              </div>
            `).join("")}
          </div>
        ` : ""}
      </div>

      <div class="card">
        <h3 class="card-title" style="margin-bottom:10px;">Account, App &amp; Policies</h3>
        <p class="card-sub" style="margin-bottom:14px;">Official Kolistefre AI School links and privacy controls.</p>
        <div style="display:flex;flex-direction:column;gap:8px;margin-bottom:18px;">
          <a class="btn btn-secondary" href="${PLAY_STORE_URL}" target="_blank" rel="noopener noreferrer">&#9654; Open Android App on Google Play</a>
          <button class="btn btn-outline" type="button" data-nav="privacy">&#128274; Privacy Policy ${state.isMasterAdmin ? "(Edit)" : ""}</button>
          <button class="btn btn-outline" type="button" data-nav="terms">&#128196; Terms &amp; Conditions ${state.isMasterAdmin ? "(Edit)" : ""}</button>
          ${isProtectedRole ? `
            <div class="alert info" style="margin-bottom:0;">
              <strong>&#128737; Protected ${esc(state.roleLabel)} Data:</strong>
              ${state.isMasterAdmin
                ? "Master Admin data is permanently protected and can never be deleted."
                : "Staff & Batch Manager data cannot be deleted unless explicitly approved by Master Admin."}
            </div>
          ` : `
            <a class="btn btn-outline" style="color:var(--danger);border-color:color-mix(in srgb,var(--danger) 40%,transparent);" href="./delete-account.html">&#128465; Delete Account &amp; Data</a>
          `}
          <a class="btn btn-outline" href="mailto:${SUPPORT_EMAIL}">&#9993; Email Support (${SUPPORT_EMAIL})</a>
        </div>

        ${state.helpline?.phoneNumber ? `
          <div class="alert info" style="margin-bottom:0;">
            <strong>Helpline:</strong> ${esc(state.helpline.phoneNumber)}<br />
            ${state.helpline.supportHours ? `<span>Hours: ${esc(state.helpline.supportHours)}</span>` : ""}
          </div>
        ` : ""}
      </div>
    </div>

    <div class="card" style="margin-top:18px;">
      <h3 class="card-title" style="margin-bottom:10px;">Raise a Support Ticket</h3>
      <form id="ticketForm">
        <div class="grid-2">
          <div class="field">
            <label for="ticketCategory">Category</label>
            <select class="select" id="ticketCategory">
              <option value="Batch Access">Batch Access</option>
              <option value="Live Class / Zoom">Live Class / Zoom</option>
              <option value="Payment">Payment</option>
              <option value="Technical Issue">Technical Issue</option>
            </select>
          </div>
          <div class="field">
            <label for="ticketSubject">Subject</label>
            <input class="input" id="ticketSubject" type="text" maxlength="110" placeholder="Short summary of your issue" required />
          </div>
        </div>
        <div class="field">
          <label for="ticketMessage">Message</label>
          <textarea class="textarea" id="ticketMessage" maxlength="1400" placeholder="Explain how our support team can help..." required></textarea>
        </div>
        <button class="btn btn-primary btn-sm" type="submit">Submit Support Ticket</button>
      </form>

      ${state.supportTickets.length > 0 ? `
        <div style="margin-top:18px;">
          <h4 style="margin:0 0 10px;font-size:15px;">My Support Tickets (${state.supportTickets.length})</h4>
          ${state.supportTickets
            .map(
              (t) => `
                <div class="row-item" style="flex-direction:column;align-items:stretch;">
                  <div style="display:flex;justify-content:space-between;gap:10px;align-items:center;">
                    <div class="row-title">${esc(t.subject)}</div>
                    <span class="badge ${t.status === "RESOLVED" ? "ok" : t.status === "REPLIED" ? "zoom" : "neutral"}">${esc(t.status)}</span>
                  </div>
                  <div class="row-sub">${esc(t.category)} &bull; ${esc(formatDate(t.createdAt))}</div>
                  <div style="font-size:13.5px;margin-top:6px;">${esc(t.message)}</div>
                  ${t.replyText ? `<div class="alert info" style="margin-top:8px;margin-bottom:0;"><strong>${esc(t.repliedByName || "Support")}:</strong> ${esc(t.replyText)}</div>` : ""}
                </div>
              `
            )
            .join("")}
        </div>
      ` : ""}
    </div>
  `;
}

// ---------------- Public Feedback & Admin Moderation ----------------

function renderStarsHtml(rating) {
  const n = Math.max(0, Math.min(5, Math.round(Number(rating) || 0)));
  let html = "";
  for (let i = 1; i <= 5; i += 1) {
    html += i <= n ? "&#9733;" : `<span class="star-dim">&#9733;</span>`;
  }
  return html;
}

function computeFeedbackStats() {
  const total = state.feedback.length;
  if (total === 0) {
    return { total: 0, avg: 0, avgText: "0.0", fiveStar: 0 };
  }
  const sum = state.feedback.reduce((acc, item) => acc + (Number(item.rating) || 0), 0);
  const fiveStar = state.feedback.filter((item) => Number(item.rating) === 5).length;
  const avg = sum / total;
  return { total, avg, avgText: avg.toFixed(1), fiveStar };
}

function buildFeedbackSummaryHtml() {
  const stats = computeFeedbackStats();
  return `
    <section class="feedback-hero">
      <div>
        <div class="hero-eyebrow">Community Reviews &bull; Public Wall</div>
        <h2>Student Feedback &amp; Reviews</h2>
        <p>Read real feedback shared by Kolistefre AI School learners across Android and Desktop. Sign in with Google to post your own rating and review.${state.isMasterAdmin ? ` <strong>Admin moderation is active</strong> — you can remove any entry below.` : ""}</p>
      </div>
      <div class="feedback-score-box">
        <div class="feedback-score-big">${stats.avgText}</div>
        <div class="feedback-score-stars" aria-label="Average rating ${stats.avgText} out of 5">${renderStarsHtml(stats.avg)}</div>
        <div class="feedback-score-sub">${stats.total} review${stats.total === 1 ? "" : "s"} &bull; ${stats.fiveStar} five-star</div>
      </div>
    </section>

    <div class="grid-stats">
      <div class="stat-card">
        <div class="stat-val">${stats.total}</div>
        <div class="stat-label">Total Feedback</div>
      </div>
      <div class="stat-card">
        <div class="stat-val">${stats.avgText} / 5</div>
        <div class="stat-label">Average Rating</div>
      </div>
      <div class="stat-card">
        <div class="stat-val">${stats.fiveStar}</div>
        <div class="stat-label">5-Star Reviews</div>
      </div>
      <div class="stat-card">
        <div class="stat-val">${state.isMasterAdmin ? "Admin" : "Public"}</div>
        <div class="stat-label">${state.isMasterAdmin ? "Moderation Enabled" : "Visible to Everyone"}</div>
      </div>
    </div>
  `;
}

function buildFeedbackListHtml() {
  const rows = state.feedback;
  const filtered = state.feedbackFilter === "ALL"
    ? rows
    : rows.filter((item) => item.category === state.feedbackFilter);

  const chipItems = [
    { key: "ALL", label: `All (${rows.length})` },
    ...FEEDBACK_CATEGORIES.map((cat) => ({
      key: cat,
      label: `${cat} (${rows.filter((item) => item.category === cat).length})`,
    })),
  ];

  let listContent = "";
  if (state.feedbackError) {
    listContent = `<div class="alert error">${esc(state.feedbackError)}</div>`;
  } else if (!state.feedbackLoaded) {
    listContent = `
      <div class="empty">
        <div class="empty-icon">&#9203;</div>
        <h4>Loading feedback...</h4>
        <p>Fetching the latest reviews from Kolistefre AI School.</p>
      </div>
    `;
  } else if (filtered.length === 0) {
    listContent = `
      <div class="empty">
        <div class="empty-icon">&#128172;</div>
        <h4>${rows.length === 0 ? "No feedback posted yet" : "No feedback in this category"}</h4>
        <p>${rows.length === 0 ? "Be the first learner to share your experience with Kolistefre AI School!" : "Try choosing 'All' above to view every review."}</p>
      </div>
    `;
  } else {
    listContent = `
      <div class="feedback-grid">
        ${filtered
          .map((item) => {
            const name = String(item.authorName || "Learner").trim() || "Learner";
            const initial = name.charAt(0).toUpperCase() || "L";
            const dateLabel = formatDate(item.createdAt) || "Just now";
            const ratingNum = Math.max(1, Math.min(5, Math.round(Number(item.rating) || 0)));
            return `
              <article class="feedback-card">
                <div class="feedback-card-head">
                  <div class="feedback-author">
                    <div class="avatar">${esc(initial)}</div>
                    <div style="min-width:0;">
                      <div class="feedback-author-name">${esc(name)}</div>
                      <div class="feedback-card-meta">${esc(dateLabel)}</div>
                    </div>
                  </div>
                  <div style="text-align:right;">
                    <div class="feedback-stars" aria-label="${ratingNum} out of 5 stars">${renderStarsHtml(ratingNum)}</div>
                    <div class="feedback-card-meta">${ratingNum}/5</div>
                  </div>
                </div>
                <p class="feedback-message">${esc(item.message || "")}</p>
                <div class="feedback-card-foot">
                  <span class="badge neutral">${esc(item.category || "Other")}</span>
                  ${state.isMasterAdmin ? `
                    <button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-delete-feedback="${esc(item.id)}">
                      &#128465; Delete
                    </button>
                  ` : ""}
                </div>
              </article>
            `;
          })
          .join("")}
      </div>
    `;
  }

  return `
    <div class="section-head">
      <h3>All Feedback (${filtered.length})</h3>
      ${state.isMasterAdmin ? `<span class="badge live">Master Admin Moderation</span>` : `<span class="badge ok">Public Wall</span>`}
    </div>
    <div class="chip-row">
      ${chipItems
        .map(
          (chip) => `<button class="chip ${state.feedbackFilter === chip.key ? "active" : ""}" type="button" data-feedback-filter="${esc(chip.key)}">${esc(chip.label)}</button>`
        )
        .join("")}
    </div>
    ${listContent}
  `;
}

function updateFeedbackDynamicSections() {
  const summaryWrap = document.getElementById("feedbackSummaryWrap");
  const listWrap = document.getElementById("feedbackListWrap");
  if (summaryWrap) summaryWrap.innerHTML = buildFeedbackSummaryHtml();
  if (listWrap) {
    listWrap.innerHTML = buildFeedbackListHtml();
    bindFeedbackListEvents();
  }
}

function renderFeedback() {
  const defaultName = state.feedbackAuthorName || state.profile?.displayName || state.user?.displayName || state.user?.email?.split("@")[0] || "Student";
  const selectedRating = Math.max(1, Math.min(5, Number(state.feedbackRating) || 5));

  const submitSection = state.user
    ? `
      <div class="card" style="margin-bottom:20px;">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:12px;">
          <div>
            <h3 class="card-title" style="margin-bottom:2px;">Share Your Feedback</h3>
            <div class="card-sub">Everyone can read your review. Your email address is kept private and never displayed publicly.</div>
          </div>
          ${state.isMasterAdmin ? `<span class="feedback-admin-note">&#128737; You can review &amp; delete any feedback below</span>` : ""}
        </div>

        <form id="feedbackForm">
          <div class="field">
            <label>Your Rating</label>
            <div class="rating-picker" id="ratingPicker">
              ${[1, 2, 3, 4, 5]
                .map(
                  (num) => `<button class="star-btn ${num <= selectedRating ? "active" : ""}" type="button" data-set-rating="${num}" aria-label="Rate ${num} star${num === 1 ? "" : "s"}">&#9733;</button>`
                )
                .join("")}
              <span class="rating-hint" id="ratingHint">${selectedRating}/5 &bull; ${esc(RATING_LABELS[selectedRating] || "")}</span>
            </div>
          </div>

          <div class="grid-2">
            <div class="field">
              <label for="feedbackNameInput">Display Name (Public)</label>
              <input class="input" id="feedbackNameInput" type="text" maxlength="80" value="${esc(defaultName)}" placeholder="Your name" required />
            </div>
            <div class="field">
              <label for="feedbackCategorySelect">Category</label>
              <select class="select" id="feedbackCategorySelect">
                ${FEEDBACK_CATEGORIES.map(
                  (cat) => `<option value="${esc(cat)}" ${cat === state.feedbackCategory ? "selected" : ""}>${esc(cat)}</option>`
                ).join("")}
              </select>
            </div>
          </div>

          <div class="field">
            <label for="feedbackMessageInput">Your Feedback (3 to 1000 characters)</label>
            <textarea class="textarea" id="feedbackMessageInput" maxlength="1000" minlength="3" placeholder="Tell us what you like about Kolistefre AI School or what we should improve..." required>${esc(state.feedbackDraft)}</textarea>
            <div class="char-counter" id="feedbackCharCount">${state.feedbackDraft.length} / 1000</div>
          </div>

          <div style="display:flex;gap:10px;align-items:center;flex-wrap:wrap;">
            <button class="btn btn-primary" type="submit" id="feedbackSubmitBtn" ${state.feedbackSubmitting ? "disabled" : ""}>
              ${state.feedbackSubmitting ? "Posting..." : "Post Public Feedback"}
            </button>
          </div>
        </form>
      </div>
    `
    : `
      <div class="card" style="margin-bottom:20px;display:flex;justify-content:space-between;align-items:center;gap:16px;flex-wrap:wrap;">
        <div>
          <h3 class="card-title" style="margin-bottom:4px;">Want to post your feedback?</h3>
          <p class="card-sub">Everyone can read all reviews below. Sign in with Google to share your rating &amp; feedback (your email stays private).</p>
          ${state.authError ? `<div class="alert error" style="margin-top:10px;margin-bottom:0;">${esc(state.authError)}</div>` : ""}
        </div>
        <button class="google-btn" id="feedbackSignInBtn" type="button" style="width:auto;padding:10px 18px;">
          <span class="g-badge">G</span>
          <span>Sign in to Post</span>
        </button>
      </div>
    `;

  return `
    <div id="feedbackSummaryWrap">${buildFeedbackSummaryHtml()}</div>
    ${submitSection}
    <div id="feedbackListWrap">${buildFeedbackListHtml()}</div>
  `;
}

function openDeleteFeedbackModal(feedbackId) {
  const item = state.feedback.find((f) => f.id === feedbackId);
  if (!item || !state.isMasterAdmin) return;
  openModal(`
    <div class="modal-card" style="max-width:480px;">
      <div class="modal-head">
        <h3 style="margin:0;font-size:20px;font-weight:800;">Delete Feedback?</h3>
        <button class="modal-close" type="button" id="closeModalBtn" aria-label="Close">&times;</button>
      </div>
      <p class="card-sub" style="margin-bottom:12px;">
        Are you sure you want to permanently remove this feedback from <strong>${esc(item.authorName || "Learner")}</strong>?
      </p>
      <div class="alert" style="margin-bottom:16px;white-space:pre-wrap;word-break:break-word;">${esc(item.message || "")}</div>
      <div style="display:flex;justify-content:flex-end;gap:10px;">
        <button class="btn btn-outline" type="button" id="cancelDeleteFeedbackBtn">Cancel</button>
        <button class="btn btn-primary" style="background:var(--danger);color:#fff;" type="button" id="confirmDeleteFeedbackBtn">Delete Permanently</button>
      </div>
    </div>
  `);
  document.getElementById("closeModalBtn")?.addEventListener("click", closeModal);
  document.getElementById("cancelDeleteFeedbackBtn")?.addEventListener("click", closeModal);
  document.getElementById("confirmDeleteFeedbackBtn")?.addEventListener("click", async () => {
    try {
      await deleteDoc(doc(db, "websiteFeedback", feedbackId));
      closeModal();
      toast("Feedback deleted.");
    } catch (err) {
      toast(err?.message || "Could not delete feedback.");
    }
  });
}

function bindFeedbackListEvents() {
  document.querySelectorAll("[data-feedback-filter]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.feedbackFilter = btn.dataset.feedbackFilter;
      updateFeedbackDynamicSections();
    });
  });

  document.querySelectorAll("[data-delete-feedback]").forEach((btn) => {
    btn.addEventListener("click", () => openDeleteFeedbackModal(btn.dataset.deleteFeedback));
  });
}

function openCourseModal(courseId) {
  const course = state.courses.find((c) => c.id === courseId);
  if (!course) return;
  const isEnrolled = enrolledIdSet().has(course.id);
  const isBlocked = state.blockedBatchIds.has(course.id) && !state.isTeacherOrAdmin;
  const isFree = isFreePrice(course.priceTag);
  const notifs = state.batchNotifications.filter((n) => n.batchId === course.id).slice(0, 5);
  const batchSessions = state.liveSessions.filter((s) => s.batchId === course.id);

  openModal(`
    <div class="modal-card">
      <div class="modal-head">
        <div>
          <div style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:6px;">
            <span class="badge">${esc(examLabel(course.examGoalName))}</span>
            ${course.tagLabel ? `<span class="badge ok">${esc(course.tagLabel)}</span>` : ""}
          </div>
          <h3 style="margin:0;font-size:21px;font-weight:800;">${esc(course.title)}</h3>
        </div>
        <button class="modal-close" type="button" id="closeModalBtn" aria-label="Close">&times;</button>
      </div>
      <p class="card-sub" style="margin-bottom:12px;">${esc(course.subtitle || "")}</p>
      <div class="alert" style="margin-bottom:14px;">
        <strong>Subjects:</strong> ${esc(course.subjectsCsv || "—")}<br />
        <strong>Faculty:</strong> ${esc(course.facultyName || "Faculty")} (${esc(course.facultySubject || "Educator")})<br />
        <strong>Start Date:</strong> ${esc(course.startDate || "Soon")}<br />
        <strong>Fee:</strong> ${esc(course.priceTag || "Free")} ${course.originalPriceTag ? `<span class="orig-price">${esc(course.originalPriceTag)}</span>` : ""}
      </div>

      ${isBlocked ? `
        <div class="alert error">You are blocked from this batch by the Admin or Batch Manager.</div>
      ` : isEnrolled ? `
        <div style="display:flex;gap:10px;flex-wrap:wrap;margin-bottom:16px;">
          <button class="btn btn-primary" type="button" id="modalOpenLiveBtn">Open Live &amp; Lectures</button>
          <span class="badge ok" style="align-self:center;">Enrolled &#9989;</span>
        </div>
      ` : isFree ? `
        <button class="btn btn-primary" style="width:100%;margin-bottom:14px;" type="button" id="modalEnrollFreeBtn">Enroll Free Now</button>
      ` : `
        <div class="alert info">
          Paid batch enrollment is processed securely inside the <strong>Kolistefre AI School Android app</strong> via Razorpay. Once enrolled on Android, your batch unlocks automatically on Desktop!
          <div style="margin-top:10px;">
            <a class="btn btn-primary btn-sm" href="${PLAY_STORE_URL}" target="_blank" rel="noopener noreferrer">&#9654; Enroll via Android App</a>
          </div>
        </div>
      `}

      ${isEnrolled && batchSessions.length > 0 ? `
        <h4 style="margin:12px 0 8px;">Batch Classes (${batchSessions.length})</h4>
        ${batchSessions
          .slice(0, 5)
          .map(
            (s) => `
              <div class="row-item">
                <div class="row-item-main">
                  <div class="row-title">${esc(String(s.title || "").replace(/^Recorded Live:\s*/i, ""))}</div>
                  <div class="row-sub">${esc(s.subject)} &bull; ${esc(s.teacherName)}</div>
                </div>
                <button class="btn btn-outline btn-sm" type="button" data-modal-session="${esc(s.id)}">Open</button>
              </div>
            `
          )
          .join("")}
      ` : ""}

      ${isEnrolled && notifs.length > 0 ? `
        <h4 style="margin:12px 0 8px;">Recent Batch Notices</h4>
        ${notifs
          .map(
            (n) => `
              <div class="alert" style="margin-bottom:8px;">
                <strong>${esc(n.title)}</strong><br />
                <span>${esc(n.message)}</span>
              </div>
            `
          )
          .join("")}
      ` : ""}
    </div>
  `);

  document.getElementById("closeModalBtn")?.addEventListener("click", closeModal);
  document.getElementById("modalOpenLiveBtn")?.addEventListener("click", () => {
    if (batchSessions[0]) selectSession(batchSessions[0].id, false);
    closeModal();
    navigate("live");
  });
  document.getElementById("modalEnrollFreeBtn")?.addEventListener("click", async () => {
    try {
      if (state.enrollments.length >= MAX_BATCHES_PER_STUDENT) {
        toast(`You can hold up to ${MAX_BATCHES_PER_STUDENT} active batches.`);
        return;
      }
      await setDoc(doc(db, "users", state.user.uid, "enrollments", course.id), {
        userId: state.user.uid,
        batchId: course.id,
        batchTitle: String(course.title || "Batch").slice(0, 120),
        examCategory: String(course.examGoalName || "IIT_JEE").slice(0, 32),
        status: "ACTIVE",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      await syncMyStudentRecord();
      toast(`Enrolled in ${course.title}!`);
      closeModal();
    } catch (err) {
      toast(err?.message || "Could not enroll right now.");
    }
  });
  document.querySelectorAll("[data-modal-session]").forEach((btn) => {
    btn.addEventListener("click", () => {
      selectSession(btn.dataset.modalSession, false);
      closeModal();
      navigate("live");
    });
  });
}

function startQuiz(quizId) {
  const quiz = state.quizzes.find((q) => q.id === quizId);
  if (!quiz) return;
  let questions = [];
  try {
    questions = JSON.parse(quiz.questionsJson || "[]");
  } catch {
    questions = [];
  }
  if (!Array.isArray(questions) || questions.length === 0) {
    toast("This test has no questions yet.");
    return;
  }
  state.activeQuiz = {
    quiz,
    questions,
    answers: {},
    startedAt: Date.now(),
    submitted: false,
    result: null,
  };
  renderQuizModal();
}

function renderQuizModal() {
  const aq = state.activeQuiz;
  if (!aq) return;
  const { quiz, questions, answers, submitted, result } = aq;

  openModal(`
    <div class="modal-card" style="max-width:740px;">
      <div class="modal-head">
        <div>
          <span class="badge">${esc(quiz.subject || "Test")}</span>
          <h3 style="margin:6px 0 0;font-size:20px;font-weight:800;">${esc(quiz.title)}</h3>
        </div>
        <button class="modal-close" type="button" id="closeQuizBtn" aria-label="Close">&times;</button>
      </div>

      ${submitted && result ? `
        <div class="alert info" style="text-align:center;padding:22px;">
          <div style="font-size:32px;font-weight:800;color:var(--primary);">${result.score} / ${result.maxScore}</div>
          <div style="margin-top:6px;">Correct: <strong>${result.correctCount}</strong> / ${result.totalQuestions} &bull; Time: ${result.timeSpentSeconds}s</div>
        </div>
      ` : ""}

      ${questions
        .map((item, idx) => {
          const prompt = item.question || item.prompt || item.text || `Question ${idx + 1}`;
          const opts = Array.isArray(item.options) ? item.options : [];
          const correctIdx = Number(item.correctOptionIndex ?? item.correctIndex ?? 0);
          const picked = answers[idx];
          return `
            <div class="card" style="margin-bottom:12px;">
              <div style="font-weight:700;margin-bottom:10px;">Q${idx + 1}. ${esc(prompt)}</div>
              ${opts
                .map((opt, oIdx) => {
                  let cls = "";
                  if (submitted) {
                    if (oIdx === correctIdx) cls = "correct";
                    else if (picked === oIdx && picked !== correctIdx) cls = "wrong";
                  } else if (picked === oIdx) {
                    cls = "selected";
                  }
                  return `
                    <button class="quiz-option ${cls}" type="button" data-q="${idx}" data-opt="${oIdx}" ${submitted ? "disabled" : ""}>
                      ${esc(opt)}
                    </button>
                  `;
                })
                .join("")}
            </div>
          `;
        })
        .join("")}

      <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:14px;">
        ${submitted ? `<button class="btn btn-primary" type="button" id="doneQuizBtn">Done</button>` : `<button class="btn btn-primary" type="button" id="submitQuizBtn">Submit Test</button>`}
      </div>
    </div>
  `);

  document.getElementById("closeQuizBtn")?.addEventListener("click", closeModal);
  document.getElementById("doneQuizBtn")?.addEventListener("click", closeModal);
  document.querySelectorAll("[data-q][data-opt]").forEach((btn) => {
    btn.addEventListener("click", () => {
      if (state.activeQuiz.submitted) return;
      state.activeQuiz.answers[Number(btn.dataset.q)] = Number(btn.dataset.opt);
      renderQuizModal();
    });
  });

  document.getElementById("submitQuizBtn")?.addEventListener("click", async () => {
    let correctCount = 0;
    let score = 0;
    const pos = Number(quiz.marksPerCorrect || 4);
    const neg = Number(quiz.negativeMark || 0);
    questions.forEach((item, idx) => {
      const correctIdx = Number(item.correctOptionIndex ?? item.correctIndex ?? 0);
      const picked = answers[idx];
      if (picked === undefined) return;
      if (picked === correctIdx) {
        correctCount += 1;
        score += pos;
      } else {
        score -= neg;
      }
    });
    const maxScore = Math.max(1, questions.length * pos);
    const clampedScore = Math.max(-100, Math.min(400, score));
    const timeSpentSeconds = Math.max(1, Math.min(7200, Math.round((Date.now() - aq.startedAt) / 1000)));
    aq.submitted = true;
    aq.result = { score: clampedScore, maxScore, correctCount, totalQuestions: questions.length, timeSpentSeconds };

    try {
      const attemptId = sanitizeDocId(`att_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`);
      await setDoc(doc(db, "users", state.user.uid, "quizAttempts", attemptId), {
        userId: state.user.uid,
        quizId: String(quiz.id).slice(0, 64),
        quizTitle: String(quiz.title || "Test").slice(0, 120),
        subject: String(quiz.subject || "General").slice(0, 40),
        score: clampedScore,
        maxScore,
        correctCount,
        totalQuestions: questions.length,
        timeSpentSeconds,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      await syncMyStudentRecord({
        testsAttempted: state.quizAttempts.length + 1,
        latestTestTitle: String(quiz.title || "Test").slice(0, 120),
        latestTestScore: `${clampedScore}/${maxScore}`,
      });
      toast("Test submitted & synced!");
    } catch (err) {
      toast(err?.message || "Scored locally, could not sync attempt.");
    }
    renderQuizModal();
  });
}

function bindDynamicEvents() {
  document.getElementById("googleSignInBtn")?.addEventListener("click", handleSignIn);
  document.getElementById("signOutBtn")?.addEventListener("click", handleSignOut);

  document.querySelectorAll("[data-nav]").forEach((btn) => {
    btn.addEventListener("click", () => navigate(btn.dataset.nav));
  });
  document.querySelectorAll("[data-open-course]").forEach((btn) => {
    btn.addEventListener("click", () => openCourseModal(btn.dataset.openCourse));
  });
  document.querySelectorAll("[data-open-session]").forEach((btn) => {
    btn.addEventListener("click", () => {
      selectSession(btn.dataset.openSession, false);
      navigate("live");
    });
  });
  document.querySelectorAll("[data-copy]").forEach((btn) => {
    btn.addEventListener("click", () => copyText(btn.dataset.copy, btn.dataset.copyLabel || "Text"));
  });
  document.querySelectorAll("[data-batch-filter]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.batchFilter = btn.dataset.batchFilter;
      render();
    });
  });
  const searchInput = document.getElementById("batchSearchInput");
  searchInput?.addEventListener("input", () => {
    state.batchSearch = searchInput.value;
    const pos = searchInput.selectionStart;
    render();
    const next = document.getElementById("batchSearchInput");
    if (next) {
      next.focus();
      try { next.setSelectionRange(pos, pos); } catch {}
    }
  });

  document.getElementById("chatForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const input = document.getElementById("chatInput");
    const doubtToggle = document.getElementById("chatDoubtToggle");
    const text = input?.value.trim() || "";
    const active = state.liveSessions.find((s) => s.id === state.selectedSessionId);
    if (!text || !active) return;

    try {
      const msgId = sanitizeDocId(`msg_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`);
      await setDoc(doc(db, "liveChatMessages", msgId), {
        sessionId: active.id,
        batchId: active.batchId,
        senderUid: state.user.uid,
        senderName: (state.profile?.displayName || state.user.displayName || "Student").slice(0, 80),
        senderRole: state.isTeacherOrAdmin ? "TEACHER" : "STUDENT",
        message: text.slice(0, 800),
        doubt: Boolean(doubtToggle?.checked) && !state.isTeacherOrAdmin,
        createdAtMillis: Date.now(),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      input.value = "";
      if (doubtToggle) doubtToggle.checked = false;
    } catch (err) {
      toast(err?.message || "Could not send message.");
    }
  });

  document.querySelectorAll("[data-vote-poll]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        const pollId = btn.dataset.votePoll;
        const voteId = sanitizeDocId(`${pollId}__${state.user.uid}`);
        await setDoc(doc(db, "livePollVotes", voteId), {
          pollId,
          sessionId: btn.dataset.voteSession,
          batchId: btn.dataset.voteBatch,
          voterUid: state.user.uid,
          voterName: (state.profile?.displayName || state.user.displayName || "Student").slice(0, 80),
          selectedOptionIndex: Number(btn.dataset.voteIdx),
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
        toast("Vote recorded!");
      } catch (err) {
        toast(err?.message || "Could not submit vote.");
      }
    });
  });

  document.querySelectorAll("[data-start-quiz]").forEach((btn) => {
    btn.addEventListener("click", () => startQuiz(btn.dataset.startQuiz));
  });

  document.getElementById("newNoteForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const title = document.getElementById("noteTitle").value.trim();
    const subject = document.getElementById("noteSubject").value.trim() || "General";
    const content = document.getElementById("noteContent").value.trim();
    if (!title || !content) return;
    try {
      const noteId = sanitizeDocId(`note_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`);
      await setDoc(doc(db, "users", state.user.uid, "studyNotes", noteId), {
        userId: state.user.uid,
        title: title.slice(0, 120),
        subject: subject.slice(0, 40),
        content: content.slice(0, 2000),
        resolved: false,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      await syncMyStudentRecord({ totalStudyNotes: state.studyNotes.length + 1 });
      toast("Note saved!");
    } catch (err) {
      toast(err?.message || "Could not save note.");
    }
  });

  document.querySelectorAll("[data-toggle-note]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const note = state.studyNotes.find((n) => n.id === btn.dataset.toggleNote);
      if (!note) return;
      try {
        await updateDoc(doc(db, "users", state.user.uid, "studyNotes", note.id), {
          resolved: !note.resolved,
          updatedAt: serverTimestamp(),
        });
      } catch (err) {
        toast(err?.message || "Could not update note.");
      }
    });
  });

  document.querySelectorAll("[data-delete-chat]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      if (!state.isMasterAdmin) return;
      try {
        await deleteDoc(doc(db, "liveChatMessages", btn.dataset.deleteChat));
        toast("Chat message deleted.");
      } catch (err) {
        toast(err?.message || "Could not delete chat message.");
      }
    });
  });

  document.querySelectorAll("[data-delete-note]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await deleteDoc(doc(db, "users", state.user.uid, "studyNotes", btn.dataset.deleteNote));
        await syncMyStudentRecord({ totalStudyNotes: Math.max(0, state.studyNotes.length - 1) });
        toast("Note deleted");
      } catch (err) {
        toast(err?.message || "Could not delete note.");
      }
    });
  });

  document.getElementById("profileForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const displayName = document.getElementById("profileName").value.trim();
    const examGoal = document.getElementById("profileGoal").value;
    const phoneNumber = (document.getElementById("profilePhone")?.value || "").trim().slice(0, 24);
    const address = (document.getElementById("profileAddress")?.value || "").trim().slice(0, 240);
    if (!displayName) return;
    try {
      await updateDoc(doc(db, "users", state.user.uid), {
        displayName: displayName.slice(0, 80),
        examGoal,
        updatedAt: serverTimestamp(),
      });
      await syncMyStudentRecord({ displayName, examGoal, phoneNumber, address });
      toast("Profile updated & synced!");
    } catch (err) {
      toast(err?.message || "Could not update profile.");
    }
  });

  document.getElementById("ticketForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const category = document.getElementById("ticketCategory").value;
    const subject = document.getElementById("ticketSubject").value.trim();
    const message = document.getElementById("ticketMessage").value.trim();
    if (!subject || !message) return;
    try {
      const ticketId = sanitizeDocId(`tkt_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`);
      await setDoc(doc(db, "supportTickets", ticketId), {
        studentUid: state.user.uid,
        studentName: (state.profile?.displayName || state.user.displayName || "Student").slice(0, 80),
        studentEmail: (state.user.email || "").slice(0, 160),
        studentPhone: "",
        category: category.slice(0, 60),
        subject: subject.slice(0, 120),
        message: message.slice(0, 1500),
        status: "OPEN",
        replyText: "",
        repliedByName: "",
        repliedByRole: "",
        repliedByEmail: "",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      toast("Support ticket submitted!");
      document.getElementById("ticketSubject").value = "";
      document.getElementById("ticketMessage").value = "";
    } catch (err) {
      toast(err?.message || "Could not submit ticket.");
    }
  });

  document.getElementById("feedbackSignInBtn")?.addEventListener("click", handleSignIn);

  document.querySelectorAll("[data-set-rating]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const val = Number(btn.dataset.setRating) || 5;
      state.feedbackRating = val;
      document.querySelectorAll("[data-set-rating]").forEach((star) => {
        star.classList.toggle("active", Number(star.dataset.setRating) <= val);
      });
      const hint = document.getElementById("ratingHint");
      if (hint) hint.textContent = `${val}/5 \u2022 ${RATING_LABELS[val] || ""}`;
    });
  });

  const fbNameInput = document.getElementById("feedbackNameInput");
  fbNameInput?.addEventListener("input", () => {
    state.feedbackAuthorName = fbNameInput.value;
  });

  const fbCatSelect = document.getElementById("feedbackCategorySelect");
  fbCatSelect?.addEventListener("change", () => {
    state.feedbackCategory = fbCatSelect.value;
  });

  const fbMsgInput = document.getElementById("feedbackMessageInput");
  fbMsgInput?.addEventListener("input", () => {
    state.feedbackDraft = fbMsgInput.value;
    const counter = document.getElementById("feedbackCharCount");
    if (counter) counter.textContent = `${state.feedbackDraft.length} / 1000`;
  });

  document.getElementById("feedbackForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.user || state.feedbackSubmitting) return;
    const authorName = (document.getElementById("feedbackNameInput")?.value || "").trim().slice(0, 80);
    const category = document.getElementById("feedbackCategorySelect")?.value || "App Experience";
    const message = (document.getElementById("feedbackMessageInput")?.value || "").trim();
    const rating = Math.max(1, Math.min(5, Math.round(Number(state.feedbackRating) || 5)));

    if (!authorName) {
      toast("Please enter your display name.");
      return;
    }
    if (message.length < 3) {
      toast("Please write at least 3 characters of feedback.");
      return;
    }

    state.feedbackSubmitting = true;
    const submitBtn = document.getElementById("feedbackSubmitBtn");
    if (submitBtn) {
      submitBtn.disabled = true;
      submitBtn.textContent = "Posting...";
    }

    try {
      const fbId = sanitizeDocId(`fb_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`);
      await setDoc(doc(db, "websiteFeedback", fbId), {
        authorUid: state.user.uid,
        authorName,
        rating,
        category: FEEDBACK_CATEGORIES.includes(category) ? category : "Other",
        message: message.slice(0, 1000),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      state.feedbackDraft = "";
      state.feedbackRating = 5;
      toast("Thank you! Your feedback is now live.");
      render();
    } catch (err) {
      toast(err?.message || "Could not post feedback right now.");
    } finally {
      state.feedbackSubmitting = false;
      const btn = document.getElementById("feedbackSubmitBtn");
      if (btn) {
        btn.disabled = false;
        btn.textContent = "Post Public Feedback";
      }
    }
  });

  bindFeedbackListEvents();
  bindLegalEvents();
  if (state.user) {
    bindRolePanelEvents({ db, state, esc, formatDate, toast, render, openModal, closeModal, selectSession, navigate });
  }
}

// ---------------- Public Legal Pages (Privacy Policy & Terms) ----------------

function getLegalDocData(pageId) {
  const defaults = pageId === "privacyPolicy" ? DEFAULT_PRIVACY_POLICY : DEFAULT_TERMS_AND_CONDITIONS;
  const live = state.legalPages[pageId];
  return {
    existsInDb: Boolean(live),
    title: live?.title || defaults.title,
    effectiveDate: live?.effectiveDate || defaults.effectiveDate,
    content: live?.content || defaults.content,
    defaults,
    standaloneFile: pageId === "privacyPolicy" ? "./privacy-policy.html" : "./terms.html",
    routeKey: pageId === "privacyPolicy" ? "privacy" : "terms",
  };
}

function renderLegalPage(pageId) {
  const info = getLegalDocData(pageId);
  const isEditing = state.isMasterAdmin && state.legalEditing === pageId;

  if (isEditing) {
    return `
      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:14px;">
          <div>
            <span class="badge live">Master Admin Editor</span>
            <h2 style="margin:8px 0 2px;font-size:22px;font-weight:800;">Edit ${esc(info.defaults.title)}</h2>
            <p class="card-sub">Changes publish live to both this portal and <code>${esc(info.standaloneFile.replace("./", ""))}</code>.</p>
          </div>
          <button class="btn btn-outline btn-sm" type="button" id="cancelLegalEditBtn">Cancel</button>
        </div>

        <form id="legalEditForm" data-legal-page="${esc(pageId)}">
          <div class="grid-2">
            <div class="field">
              <label for="legalTitleInput">Page Title</label>
              <input class="input" id="legalTitleInput" type="text" maxlength="120" value="${esc(info.title)}" required />
            </div>
            <div class="field">
              <label for="legalDateInput">Effective / Last Updated Date</label>
              <input class="input" id="legalDateInput" type="text" maxlength="60" value="${esc(info.effectiveDate)}" required />
            </div>
          </div>

          <div class="field">
            <label for="legalContentInput">Document Content (Plain text: use <code>## Heading</code> for headings and <code>- item</code> for bullets)</label>
            <textarea class="textarea legal-editor-area" id="legalContentInput" minlength="10" maxlength="20000" required>${esc(info.content)}</textarea>
            <div class="char-counter" id="legalCharCount">${info.content.length} / 20000</div>
          </div>

          <div style="display:flex;gap:10px;flex-wrap:wrap;align-items:center;">
            <button class="btn btn-primary" type="submit" id="saveLegalBtn" ${state.legalSaving ? "disabled" : ""}>
              ${state.legalSaving ? "Publishing..." : "Save & Publish Live"}
            </button>
            <button class="btn btn-outline" type="button" id="resetLegalDefaultBtn" data-legal-page="${esc(pageId)}">Load Default Template</button>
            <button class="btn btn-outline" type="button" id="cancelLegalEditBtn2">Cancel</button>
          </div>
        </form>
      </div>
    `;
  }

  return `
    <div class="card">
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:14px;flex-wrap:wrap;margin-bottom:16px;">
        <div>
          <span class="badge ok">Kolistefre AI School</span>
          <h2 style="margin:8px 0 6px;font-size:26px;font-weight:800;">${esc(info.title)}</h2>
          <div class="row-sub">
            <strong>Effective / Last Updated:</strong> ${esc(info.effectiveDate)} &bull;
            <strong>Contact:</strong> <a href="mailto:${SUPPORT_EMAIL}">${SUPPORT_EMAIL}</a>
          </div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          <a class="btn btn-outline btn-sm" href="${esc(info.standaloneFile)}" target="_blank" rel="noopener noreferrer">Open Direct URL</a>
          ${state.isMasterAdmin ? `
            <button class="btn btn-primary btn-sm" type="button" id="startLegalEditBtn" data-legal-page="${esc(pageId)}">
              &#9998; Edit ${esc(info.defaults.title)}
            </button>
          ` : !state.user ? `
            <button class="btn btn-outline btn-sm" type="button" id="legalAdminSignInBtn">Admin Sign In</button>
          ` : ""}
        </div>
      </div>

      <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:18px;">
        <button class="chip ${pageId === "privacyPolicy" ? "active" : ""}" type="button" data-nav="privacy">Privacy Policy</button>
        <button class="chip ${pageId === "termsAndConditions" ? "active" : ""}" type="button" data-nav="terms">Terms &amp; Conditions</button>
        <a class="chip" href="./delete-account.html" style="text-decoration:none;display:inline-flex;align-items:center;">Delete Account &amp; Data</a>
      </div>

      <div class="legal-doc-body">
        ${renderPlainLegalContent(info.content)}
      </div>

      <div class="alert" style="margin-top:22px;margin-bottom:0;">
        <strong>${esc(COPYRIGHT_LINE)}</strong><br />
        <span>App Package: <code>com.aistudio.vidyawallah.xkqrmp</code></span>
      </div>
    </div>
  `;
}

function bindLegalEvents() {
  document.getElementById("legalAdminSignInBtn")?.addEventListener("click", handleSignIn);

  document.getElementById("startLegalEditBtn")?.addEventListener("click", (e) => {
    state.legalEditing = e.currentTarget.dataset.legalPage;
    render();
  });

  const cancelEdit = () => {
    state.legalEditing = null;
    render();
  };
  document.getElementById("cancelLegalEditBtn")?.addEventListener("click", cancelEdit);
  document.getElementById("cancelLegalEditBtn2")?.addEventListener("click", cancelEdit);

  const contentArea = document.getElementById("legalContentInput");
  contentArea?.addEventListener("input", () => {
    const c = document.getElementById("legalCharCount");
    if (c) c.textContent = `${contentArea.value.length} / 20000`;
  });

  document.getElementById("resetLegalDefaultBtn")?.addEventListener("click", (e) => {
    const pageId = e.currentTarget.dataset.legalPage;
    const defaults = pageId === "privacyPolicy" ? DEFAULT_PRIVACY_POLICY : DEFAULT_TERMS_AND_CONDITIONS;
    const titleEl = document.getElementById("legalTitleInput");
    const dateEl = document.getElementById("legalDateInput");
    const bodyEl = document.getElementById("legalContentInput");
    const c = document.getElementById("legalCharCount");
    if (titleEl) titleEl.value = defaults.title;
    if (dateEl) dateEl.value = defaults.effectiveDate;
    if (bodyEl) bodyEl.value = defaults.content;
    if (c) c.textContent = `${defaults.content.length} / 20000`;
    toast("Default template loaded — click Save & Publish to apply.");
  });

  document.getElementById("legalEditForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.isMasterAdmin || state.legalSaving) return;
    const pageId = e.currentTarget.dataset.legalPage;
    const title = (document.getElementById("legalTitleInput")?.value || "").trim().slice(0, 120);
    const effectiveDate = (document.getElementById("legalDateInput")?.value || "").trim().slice(0, 60);
    const content = (document.getElementById("legalContentInput")?.value || "").trim();

    if (!title || !effectiveDate || content.length < 10) {
      toast("Please fill title, date, and at least 10 characters of content.");
      return;
    }

    state.legalSaving = true;
    const saveBtn = document.getElementById("saveLegalBtn");
    if (saveBtn) {
      saveBtn.disabled = true;
      saveBtn.textContent = "Publishing...";
    }

    try {
      const ref = doc(db, "legalPages", pageId);
      const existsInDb = Boolean(state.legalPages[pageId]);
      const clippedContent = content.slice(0, 20000);
      if (existsInDb) {
        await updateDoc(ref, {
          title,
          effectiveDate,
          content: clippedContent,
          updatedByUid: state.user.uid,
          updatedAt: serverTimestamp(),
        });
      } else {
        await setDoc(ref, {
          title,
          effectiveDate,
          content: clippedContent,
          updatedByUid: state.user.uid,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
      }
      state.legalEditing = null;
      toast("Published live!");
      render();
    } catch (err) {
      toast(err?.message || "Could not publish legal page.");
    } finally {
      state.legalSaving = false;
      const btn = document.getElementById("saveLegalBtn");
      if (btn) {
        btn.disabled = false;
        btn.textContent = "Save & Publish Live";
      }
    }
  });
}

function render() {
  renderTopbar();

  if (state.route === "feedback") {
    els.mainContent.innerHTML = renderFeedback();
    bindDynamicEvents();
    return;
  }
  if (state.route === "privacy") {
    els.mainContent.innerHTML = renderLegalPage("privacyPolicy");
    bindDynamicEvents();
    return;
  }
  if (state.route === "terms") {
    els.mainContent.innerHTML = renderLegalPage("termsAndConditions");
    bindDynamicEvents();
    return;
  }

  if (!state.authReady) {
    els.mainContent.innerHTML = `
      <div class="empty">
        <div class="empty-icon">&#9203;</div>
        <h4>Connecting to Kolistefre AI School...</h4>
        <p>Please wait a moment while your cloud classroom loads.</p>
      </div>
    `;
    return;
  }

  if (!state.user) {
    els.mainContent.innerHTML = renderAuthScreen();
    bindDynamicEvents();
    return;
  }

  const rpCtx = { db, state, esc, formatDate, toast, render, openModal, closeModal, selectSession, navigate };
  let html = "";
  switch (state.route) {
    case "batches":
      html = renderBatches();
      break;
    case "live":
      html = renderLive();
      break;
    case "tests":
      html = renderTests();
      break;
    case "notes":
      html = renderNotes();
      break;
    case "profile":
      html = renderProfile();
      break;
    case "admin":
      html = state.isMasterAdmin ? renderAdminConsole(rpCtx) : `<div class="alert error">Master Admin access required.</div>`;
      break;
    case "teacher":
      html = (state.isMasterAdmin || state.isTeacher) ? renderTeacherStudio(rpCtx) : `<div class="alert error">Teacher access required.</div>`;
      break;
    case "staff":
      html = (state.isMasterAdmin || state.isStaff) ? renderStaffDesk(rpCtx) : `<div class="alert error">Staff access required.</div>`;
      break;
    case "manager":
      html = (state.isMasterAdmin || state.isBatchManager) ? renderBatchManagerPanel(rpCtx) : `<div class="alert error">Batch Manager access required.</div>`;
      break;
    case "studentdata":
      html = (state.isMasterAdmin || state.isStudentDataViewer) ? renderStudentDataPanel(rpCtx) : `<div class="alert error">Student Data Viewer access required.</div>`;
      break;
    default:
      html = renderExplore();
  }
  els.mainContent.innerHTML = html;
  bindDynamicEvents();
}

// ---------------- Boot ----------------

initTheme();
const initialHash = window.location.hash.replace(/^#/, "");
if (HASH_ROUTES.has(initialHash)) {
  state.route = initialHash;
}
syncNavHighlight();
document.querySelectorAll("[data-nav-footer]").forEach((el) => {
  el.addEventListener("click", (e) => {
    e.preventDefault();
    navigate(el.dataset.navFooter);
  });
});
window.addEventListener("hashchange", () => {
  const h = window.location.hash.replace(/^#/, "");
  if (HASH_ROUTES.has(h) && state.route !== h) {
    state.route = h;
    state.legalEditing = null;
    syncNavHighlight();
    render();
  }
});

// Public feedback wall & legal documents load immediately for everyone
attachPublicFeedbackListener();
attachPublicLegalListeners();

onAuthStateChanged(auth, async (user) => {
  state.authReady = true;
  state.user = user;
  if (!user) {
    state.profile = null;
    resetRoleState();
    state.legalEditing = null;
    clearUnsubs(state.sessionUnsubs);
    clearUnsubs(state.unsubs);
    render();
    return;
  }
  await detectUserRole(user);
  try {
    await ensureStudentProfile(user);
  } catch (err) {
    console.warn("Profile init warning:", err);
  }
  attachUserListeners(user);
  render();
});
