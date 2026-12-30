// Complete Role-Synced Console for Kolistefre AI School Desktop Web Portal
// Connects 1:1 with the exact same Cloud Firestore collections used by the Android app.

import {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  serverTimestamp,
  collection,
  query,
  where,
  getDocs,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";

const MASTER_ADMIN_EMAIL = "kolistefre54@gmail.com";

const VALID_ROLES = [
  { key: "TEACHER", label: "Teacher" },
  { key: "STAFF", label: "Staff" },
  { key: "TEACHER_AND_STAFF", label: "Teacher & Staff" },
  { key: "BATCH_MANAGER", label: "Batch Manager" },
  { key: "STUDENT_DATA_VIEWER", label: "Student Data Viewer" },
  { key: "INACTIVE", label: "Inactive (Revoke)" },
];

const EXAM_GOALS_LIST = [
  { key: "IIT_JEE", label: "IIT JEE" },
  { key: "NEET", label: "NEET" },
  { key: "UPSC", label: "UPSC" },
  { key: "BOARDS_10", label: "Class 10" },
  { key: "BOARDS_12", label: "Class 12" },
];

const NOTIF_CATEGORIES = [
  { key: "CLASS_UPDATE", label: "Class Update" },
  { key: "TEST_ALERT", label: "Test Alert" },
  { key: "SCHEDULE_CHANGE", label: "Schedule Change" },
  { key: "ANNOUNCEMENT", label: "Announcement" },
];

// Matches Kotlin RoleAccessRepository.grantDocIdForEmail & BatchManagerAndNotificationRepository.assignmentDocId
async function sha256Hex(text) {
  const bytes = new TextEncoder().encode(String(text || ""));
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

export async function grantDocIdForEmail(email) {
  const hex = await sha256Hex(String(email || "").trim().toLowerCase());
  return `rg_${hex.slice(0, 40)}`;
}

export async function assignmentDocId(batchId, memberEmail) {
  const cleanBatch = String(batchId || "")
    .trim()
    .replace(/[^a-zA-Z0-9_\-]/g, "_")
    .slice(0, 48);
  const hex = await sha256Hex(String(memberEmail || "").trim().toLowerCase());
  return `${cleanBatch}__${hex.slice(0, 24)}`;
}

function isValidEmail(email) {
  const s = String(email || "").trim().toLowerCase();
  return s.length >= 5 && s.length <= 160 && /^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(s);
}

function safeId(raw) {
  return String(raw || "")
    .trim()
    .replace(/[^a-zA-Z0-9_\-]/g, "_")
    .replace(/_+/g, "_")
    .slice(0, 60) || `id_${Date.now()}`;
}

function roleLabel(key) {
  return VALID_ROLES.find((r) => r.key === key)?.label || key || "Student";
}

function hasTeachRole(role) {
  return role === "TEACHER" || role === "TEACHER_AND_STAFF";
}

function hasStaffRole(role) {
  return role === "STAFF" || role === "TEACHER_AND_STAFF";
}

// Helper to keep roleGrants + teacherAccessEmails + staffAccessEmails + batchManagerEmails synced with Android
async function upsertRoleEverywhere(db, user, params) {
  const emailLower = String(params.email || "").trim().toLowerCase();
  if (!isValidEmail(emailLower)) throw new Error("Please enter a valid Google email address.");
  if (emailLower === MASTER_ADMIN_EMAIL) {
    throw new Error("Master Admin account is permanently protected and cannot be modified here.");
  }
  const role = params.role;
  const name = String(params.name || "Member").trim().slice(0, 80) || "Member";
  const subjectOrDept = String(params.subjectOrDept || roleLabel(role)).trim().slice(0, 80) || "General";
  const managedBatchId = String(params.managedBatchId || "").trim().slice(0, 64);
  const managedBatchTitle = String(params.managedBatchTitle || "").trim().slice(0, 120);
  const grantedByEmail = String(user.email || "").trim().toLowerCase().slice(0, 160);

  if (role === "BATCH_MANAGER" && !managedBatchId) {
    throw new Error("Select a managed batch when assigning Batch Manager.");
  }

  const grantId = await grantDocIdForEmail(emailLower);
  const grantRef = doc(db, "roleGrants", grantId);
  const grantSnap = await getDoc(grantRef);

  const grantPayload = {
    email: emailLower,
    name,
    subjectOrDept,
    role,
    grantedByUid: user.uid,
    grantedByEmail,
    updatedAt: serverTimestamp(),
  };
  if (managedBatchId) {
    grantPayload.managedBatchId = managedBatchId;
    grantPayload.managedBatchTitle = managedBatchTitle || managedBatchId;
  }

  if (grantSnap.exists()) {
    const updatePayload = {
      name,
      subjectOrDept,
      role,
      grantedByUid: user.uid,
      grantedByEmail,
      updatedAt: serverTimestamp(),
    };
    if (params.isMasterAdmin && managedBatchId) {
      updatePayload.managedBatchId = managedBatchId;
      updatePayload.managedBatchTitle = managedBatchTitle || managedBatchId;
    } else if (managedBatchTitle) {
      updatePayload.managedBatchTitle = managedBatchTitle;
    }
    await updateDoc(grantRef, updatePayload);
  } else {
    grantPayload.createdAt = serverTimestamp();
    await setDoc(grantRef, grantPayload);
  }

  // Sync teacherAccessEmails
  const teacherRef = doc(db, "teacherAccessEmails", emailLower);
  const tSnap = await getDoc(teacherRef);
  if (hasTeachRole(role)) {
    const tData = {
      email: emailLower,
      role,
      syncedByUid: user.uid,
      updatedAt: serverTimestamp(),
    };
    if (managedBatchId) tData.managedBatchId = managedBatchId;
    if (tSnap.exists()) {
      const upd = { role, syncedByUid: user.uid, updatedAt: serverTimestamp() };
      if (params.isMasterAdmin && managedBatchId) upd.managedBatchId = managedBatchId;
      await updateDoc(teacherRef, upd);
    } else {
      tData.createdAt = serverTimestamp();
      await setDoc(teacherRef, tData);
    }
  } else if (tSnap.exists()) {
    await deleteDoc(teacherRef).catch(() => {});
  }

  // Sync staffAccessEmails (only Master Admin can delete staff access)
  const staffRef = doc(db, "staffAccessEmails", emailLower);
  const sSnap = await getDoc(staffRef);
  if (hasStaffRole(role)) {
    const sData = {
      email: emailLower,
      role,
      syncedByUid: user.uid,
      updatedAt: serverTimestamp(),
    };
    if (managedBatchId) sData.managedBatchId = managedBatchId;
    if (sSnap.exists()) {
      const upd = { role, syncedByUid: user.uid, updatedAt: serverTimestamp() };
      if (params.isMasterAdmin && managedBatchId) upd.managedBatchId = managedBatchId;
      await updateDoc(staffRef, upd);
    } else {
      sData.createdAt = serverTimestamp();
      await setDoc(staffRef, sData);
    }
  } else if (sSnap.exists() && params.isMasterAdmin) {
    await deleteDoc(staffRef).catch(() => {});
  }

  // Sync batchManagerEmails (Master Admin only)
  if (params.isMasterAdmin) {
    const bmRef = doc(db, "batchManagerEmails", emailLower);
    const bmSnap = await getDoc(bmRef);
    if (role === "BATCH_MANAGER" && managedBatchId) {
      if (bmSnap.exists()) {
        await updateDoc(bmRef, {
          name,
          managedBatchId,
          managedBatchTitle: managedBatchTitle || managedBatchId,
          syncedByUid: user.uid,
          updatedAt: serverTimestamp(),
        });
      } else {
        await setDoc(bmRef, {
          email: emailLower,
          name,
          managedBatchId,
          managedBatchTitle: managedBatchTitle || managedBatchId,
          syncedByUid: user.uid,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
      }
    } else if (bmSnap.exists()) {
      await deleteDoc(bmRef).catch(() => {});
    }
  }

  // Sync batchTeamAssignments when scoped to a batch & non-manager team role
  if (managedBatchId && ["TEACHER", "STAFF", "TEACHER_AND_STAFF", "STUDENT_DATA_VIEWER"].includes(role)) {
    const aId = await assignmentDocId(managedBatchId, emailLower);
    const aRef = doc(db, "batchTeamAssignments", aId);
    const aSnap = await getDoc(aRef);
    const mgrEmail = params.managerEmail && isValidEmail(params.managerEmail) ? params.managerEmail.toLowerCase() : grantedByEmail;
    if (aSnap.exists()) {
      await updateDoc(aRef, {
        batchTitle: managedBatchTitle || managedBatchId,
        memberId: grantId,
        memberName: name,
        memberRole: role,
        assignedSubject: subjectOrDept,
        managerEmail: mgrEmail,
        updatedByUid: user.uid,
        updatedAt: serverTimestamp(),
      });
    } else {
      await setDoc(aRef, {
        batchId: managedBatchId,
        batchTitle: managedBatchTitle || managedBatchId,
        memberId: grantId,
        memberName: name,
        memberEmail: emailLower,
        memberRole: role,
        assignedSubject: subjectOrDept,
        managerEmail: mgrEmail,
        updatedByUid: user.uid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    }
  } else if (managedBatchId && role === "INACTIVE") {
    const aId = await assignmentDocId(managedBatchId, emailLower);
    await deleteDoc(doc(db, "batchTeamAssignments", aId)).catch(() => {});
  }
}

async function revokeRoleEverywhere(db, grant, isMasterAdmin) {
  const emailLower = String(grant.email || "").trim().toLowerCase();
  if (!isValidEmail(emailLower)) return;
  if (emailLower === MASTER_ADMIN_EMAIL) {
    throw new Error("Master Admin access can never be deleted.");
  }
  if (!isMasterAdmin && (hasStaffRole(grant.role) || grant.role === "BATCH_MANAGER")) {
    throw new Error("Only Master Admin can remove Staff or Batch Manager data.");
  }
  await deleteDoc(doc(db, "teacherAccessEmails", emailLower)).catch(() => {});
  if (isMasterAdmin) {
    await deleteDoc(doc(db, "staffAccessEmails", emailLower)).catch(() => {});
    await deleteDoc(doc(db, "batchManagerEmails", emailLower)).catch(() => {});
  }
  if (grant.managedBatchId) {
    const aId = await assignmentDocId(grant.managedBatchId, emailLower);
    await deleteDoc(doc(db, "batchTeamAssignments", aId)).catch(() => {});
  }
  if (grant.id) {
    await deleteDoc(doc(db, "roleGrants", grant.id));
  }
}

async function syncAllStaffTicketsAndStudents(db, state) {
  const activeStaffEmails = state.roleGrants
    .filter((g) => hasStaffRole(g.role) && isValidEmail(g.email))
    .map((g) => g.email.trim().toLowerCase())
    .slice(0, 25);

  const tickets = state.allSupportTickets || [];
  let tSynced = 0;
  for (const t of tickets) {
    if (!t.id || !t.studentUid) continue;
    const ref = doc(db, "staffSupportTickets", t.id);
    const snap = await getDoc(ref);
    const base = {
      studentUid: t.studentUid,
      studentName: String(t.studentName || "Student").slice(0, 80),
      studentEmail: String(t.studentEmail || "").slice(0, 160),
      studentPhone: String(t.studentPhone || "").slice(0, 24),
      category: String(t.category || "General").slice(0, 60),
      subject: String(t.subject || "Ticket").slice(0, 120),
      message: String(t.message || "-").slice(0, 1500),
      status: ["OPEN", "REPLIED", "RESOLVED"].includes(t.status) ? t.status : "OPEN",
      replyText: String(t.replyText || "").slice(0, 1500),
      repliedByName: String(t.repliedByName || "").slice(0, 80),
      repliedByRole: String(t.repliedByRole || "").slice(0, 32),
      repliedByEmail: String(t.repliedByEmail || "").slice(0, 160),
      authorizedStaffEmails: activeStaffEmails,
      syncedByUid: state.user.uid,
      updatedAt: serverTimestamp(),
    };
    if (Array.isArray(t.chatMessages) && t.chatMessages.length) {
      base.chatMessages = t.chatMessages.slice(0, 50);
    }
    if (snap.exists()) {
      delete base.studentUid;
      await updateDoc(ref, base);
    } else {
      await setDoc(ref, { ...base, createdAt: serverTimestamp() });
    }
    tSynced += 1;
  }

  const students = state.allStudentRecords || [];
  let sSynced = 0;
  for (const s of students) {
    if (!s.userId) continue;
    const ref = doc(db, "staffStudentRecords", s.userId);
    const snap = await getDoc(ref);
    const payload = {
      userId: s.userId,
      email: String(s.email || "").slice(0, 160),
      displayName: String(s.displayName || "Student").slice(0, 80),
      phoneNumber: String(s.phoneNumber || "").slice(0, 24),
      address: String(s.address || "").slice(0, 240),
      examGoal: EXAM_GOALS_LIST.some((g) => g.key === s.examGoal) ? s.examGoal : "IIT_JEE",
      enrolledBatches: Array.isArray(s.enrolledBatches) ? s.enrolledBatches.slice(0, 10) : [],
      enrolledBatchCount: Math.max(0, Math.min(20, Number(s.enrolledBatchCount || 0))),
      completedLectures: Math.max(0, Math.min(10000, Number(s.completedLectures || 0))),
      totalWatchSeconds: Math.max(0, Math.min(10000000, Number(s.totalWatchSeconds || 0))),
      testsAttempted: Math.max(0, Math.min(10000, Number(s.testsAttempted || 0))),
      latestTestTitle: String(s.latestTestTitle || "").slice(0, 120),
      latestTestScore: String(s.latestTestScore || "").slice(0, 60),
      totalCorrectAnswers: Math.max(0, Math.min(1000000, Number(s.totalCorrectAnswers || 0))),
      totalQuestionsAttempted: Math.max(0, Math.min(1000000, Number(s.totalQuestionsAttempted || 0))),
      totalStudyNotes: Math.max(0, Math.min(10000, Number(s.totalStudyNotes || 0))),
      authorizedStaffEmails: activeStaffEmails,
      syncedByUid: state.user.uid,
      updatedAt: serverTimestamp(),
    };
    if (Array.isArray(s.enrolledBatchIds)) payload.enrolledBatchIds = s.enrolledBatchIds.slice(0, 10);
    if (Array.isArray(s.batchRollNumbers)) payload.batchRollNumbers = s.batchRollNumbers.slice(0, 10);
    if (snap.exists()) {
      delete payload.userId;
      await updateDoc(ref, payload);
    } else {
      await setDoc(ref, { ...payload, createdAt: serverTimestamp() });
    }
    sSynced += 1;
  }

  return { tSynced, sSynced, staffCount: activeStaffEmails.length };
}

// ---------------- Shared Reusable Builders ----------------

function buildBatchFormHtml(esc, courses, editingCourse, roleTag) {
  const c = editingCourse || {};
  const isEdit = Boolean(c.id);
  return `
    <div class="card" style="margin-bottom:18px;">
      <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;margin-bottom:12px;">
        <h3 class="card-title" style="margin:0;">${isEdit ? `Edit Batch: ${esc(c.title)}` : "Create New Batch / Course"}</h3>
        ${isEdit ? `<button class="btn btn-outline btn-sm" type="button" id="cancelEditBatchBtn">Cancel Edit</button>` : ""}
      </div>
      <form id="rpBatchForm" data-edit-id="${esc(c.id || "")}" data-role-tag="${esc(roleTag)}">
        <div class="grid-2">
          <div class="field">
            <label>Batch Title *</label>
            <input class="input" name="title" maxlength="120" value="${esc(c.title || "")}" placeholder="e.g., Lakshya JEE 2027" required />
          </div>
          <div class="field">
            <label>Exam Goal *</label>
            <select class="select" name="examGoalName">
              ${EXAM_GOALS_LIST.map((g) => `<option value="${g.key}" ${(c.examGoalName || "IIT_JEE") === g.key ? "selected" : ""}>${esc(g.label)}</option>`).join("")}
            </select>
          </div>
        </div>
        <div class="field">
          <label>Subtitle / Description</label>
          <input class="input" name="subtitle" maxlength="600" value="${esc(c.subtitle || "")}" placeholder="Complete syllabus, live classes & DPPs" />
        </div>
        <div class="grid-3">
          <div class="field">
            <label>Sale Price Tag *</label>
            <input class="input" name="priceTag" maxlength="40" value="${esc(c.priceTag || "Free")}" placeholder="Free or ₹3,499" required />
          </div>
          <div class="field">
            <label>Original Price Tag</label>
            <input class="input" name="originalPriceTag" maxlength="40" value="${esc(c.originalPriceTag || "")}" placeholder="₹5,999" />
          </div>
          <div class="field">
            <label>Start Date *</label>
            <input class="input" name="startDate" maxlength="80" value="${esc(c.startDate || "Launched Today")}" required />
          </div>
        </div>
        <div class="grid-3">
          <div class="field">
            <label>Subjects (CSV) *</label>
            <input class="input" name="subjectsCsv" maxlength="200" value="${esc(c.subjectsCsv || "Physics, Chemistry, Maths")}" required />
          </div>
          <div class="field">
            <label>Faculty Name *</label>
            <input class="input" name="facultyName" maxlength="80" value="${esc(c.facultyName || "Senior Faculty")}" required />
          </div>
          <div class="field">
            <label>Faculty Subject *</label>
            <input class="input" name="facultySubject" maxlength="60" value="${esc(c.facultySubject || "Physics")}" required />
          </div>
        </div>
        <div class="grid-3">
          <div class="field">
            <label>Batch Manager Name *</label>
            <input class="input" name="batchManagerName" maxlength="80" value="${esc(c.batchManagerName || "")}" placeholder="Manager Name" required />
          </div>
          <div class="field">
            <label>Batch Manager Google Email *</label>
            <input class="input" name="batchManagerEmail" type="email" maxlength="160" value="${esc(c.batchManagerEmail || "")}" placeholder="manager@gmail.com" required />
          </div>
          <div class="field">
            <label>Tag Badge *</label>
            <input class="input" name="tagLabel" maxlength="32" value="${esc(c.tagLabel || "COURSE")}" required />
          </div>
        </div>
        <div class="grid-2">
          <div class="field">
            <label>Cover Image URL (HTTPS optional)</label>
            <input class="input" name="coverImageUri" maxlength="2000" value="${esc(/^https?:\/\//i.test(c.coverImageUri || "") ? c.coverImageUri : "")}" placeholder="https://..." />
          </div>
          <div class="field" style="display:flex;align-items:center;gap:8px;padding-top:26px;">
            <input type="checkbox" id="rpBatchTrending" name="isTrending" ${c.isTrending ? "checked" : ""} />
            <label for="rpBatchTrending" style="margin:0;cursor:pointer;">Mark as Trending / Featured</label>
          </div>
        </div>
        <button class="btn btn-primary" type="submit">${isEdit ? "Update Batch Live" : "Publish New Batch Live"}</button>
      </form>
    </div>
  `;
}

function buildQuizCreatorHtml(esc, courses, canUniversal, defaultBatchId, draftQuestions) {
  const qRows = draftQuestions && draftQuestions.length ? draftQuestions : [
    { question: "", options: ["", "", "", ""], correctIndex: 0 },
  ];
  return `
    <div class="card" style="margin-bottom:18px;">
      <h3 class="card-title" style="margin-bottom:12px;">Create Test / DPP</h3>
      <form id="rpQuizForm">
        <div class="grid-3">
          <div class="field">
            <label>Test Title *</label>
            <input class="input" name="title" maxlength="120" placeholder="e.g., Kinematics DPP 01" required />
          </div>
          <div class="field">
            <label>Subject *</label>
            <input class="input" name="subject" maxlength="60" value="Physics" required />
          </div>
          <div class="field">
            <label>Exam Goal</label>
            <select class="select" name="examGoalName">
              ${EXAM_GOALS_LIST.map((g) => `<option value="${g.key}">${esc(g.label)}</option>`).join("")}
            </select>
          </div>
        </div>
        <div class="grid-4">
          <div class="field">
            <label>Duration (mins)</label>
            <input class="input" name="durationMinutes" type="number" min="2" max="180" value="30" required />
          </div>
          <div class="field">
            <label>+ Marks</label>
            <input class="input" name="marksPerCorrect" type="number" min="1" max="10" value="4" required />
          </div>
          <div class="field">
            <label>- Negative</label>
            <input class="input" name="negativeMark" type="number" min="0" max="5" value="1" required />
          </div>
          <div class="field">
            <label>Difficulty</label>
            <select class="select" name="difficulty">
              <option value="Easy">Easy</option>
              <option value="Moderate" selected>Moderate</option>
              <option value="Hard">Hard</option>
            </select>
          </div>
        </div>
        <div class="grid-2">
          <div class="field">
            <label>Target Batch ${canUniversal ? "(or Universal below)" : "*"}</label>
            <select class="select" name="targetBatchId" id="rpQuizBatchSelect">
              ${canUniversal ? `<option value="">-- Choose Batch --</option>` : ""}
              ${courses.map((c) => `<option value="${esc(c.id)}" ${c.id === defaultBatchId ? "selected" : ""}>${esc(c.title)}</option>`).join("")}
            </select>
          </div>
          ${canUniversal ? `
            <div class="field" style="display:flex;align-items:center;gap:8px;padding-top:26px;">
              <input type="checkbox" id="rpQuizUniversal" name="universal" checked />
              <label for="rpQuizUniversal" style="margin:0;cursor:pointer;">Universal (visible to ALL students)</label>
            </div>
          ` : `<div></div>`}
        </div>

        <div style="margin:12px 0 8px;display:flex;justify-content:space-between;align-items:center;gap:10px;">
          <strong>Questions (${qRows.length})</strong>
          <button class="btn btn-outline btn-sm" type="button" id="rpAddQuestionBtn">+ Add Question</button>
        </div>
        <div id="rpQuestionsContainer">
          ${qRows.map((q, idx) => `
            <div class="alert" style="margin-bottom:10px;">
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                <strong>Q${idx + 1}</strong>
                ${qRows.length > 1 ? `<button class="btn btn-outline btn-sm" type="button" data-remove-q="${idx}" style="color:var(--danger);">Remove</button>` : ""}
              </div>
              <input class="input" data-q-text="${idx}" placeholder="Question prompt..." value="${esc(q.question)}" style="margin-bottom:8px;" required />
              <div class="grid-2">
                ${[0, 1, 2, 3].map((oi) => `
                  <input class="input" data-q-opt="${idx}-${oi}" placeholder="Option ${oi + 1}" value="${esc(q.options?.[oi] || "")}" ${oi < 2 ? "required" : ""} />
                `).join("")}
              </div>
              <div class="field" style="margin-top:8px;margin-bottom:0;">
                <label>Correct Option</label>
                <select class="select" data-q-correct="${idx}">
                  ${[0, 1, 2, 3].map((oi) => `<option value="${oi}" ${Number(q.correctIndex) === oi ? "selected" : ""}>Option ${oi + 1}</option>`).join("")}
                </select>
              </div>
            </div>
          `).join("")}
        </div>
        <button class="btn btn-primary" type="submit">Publish Test / DPP Live</button>
      </form>
    </div>
  `;
}

// ---------------- Panel Renderers ----------------

export function renderAdminConsole(ctx) {
  const { state, esc, formatDate } = ctx;
  const tab = state.adminTab || "overview";
  const tabs = [
    { key: "overview", label: "Overview" },
    { key: "batches", label: `Batches (${state.courses.length})` },
    { key: "roles", label: `Team & Roles (${state.roleGrants.length})` },
    { key: "students", label: `Students (${state.allStudentRecords.length})` },
    { key: "tickets", label: `Tickets (${state.allSupportTickets.filter((t) => t.status === "OPEN").length})` },
    { key: "quizzes", label: `Tests (${state.quizzes.length})` },
    { key: "coupons", label: `Coupons (${state.coupons.length})` },
    { key: "logs", label: `Logs (${state.managerLogs.length})` },
    { key: "settings", label: "Settings" },
  ];

  const tabBar = `
    <div class="chip-row" style="margin-bottom:16px;">
      ${tabs.map((t) => `<button class="chip ${tab === t.key ? "active" : ""}" type="button" data-admin-tab="${t.key}">${esc(t.label)}</button>`).join("")}
    </div>
  `;

  let body = "";

  if (tab === "overview") {
    const openTickets = state.allSupportTickets.filter((t) => t.status === "OPEN").length;
    const liveCount = state.liveSessions.filter((s) => s.status === "LIVE").length;
    body = `
      <div class="grid-stats">
        <div class="stat-card"><div class="stat-val">${state.courses.length}</div><div class="stat-label">Total Batches</div></div>
        <div class="stat-card"><div class="stat-val">${state.allStudentRecords.length}</div><div class="stat-label">Registered Students</div></div>
        <div class="stat-card"><div class="stat-val">${state.roleGrants.length}</div><div class="stat-label">Teachers / Staff / Managers</div></div>
        <div class="stat-card"><div class="stat-val">${openTickets}</div><div class="stat-label">Open Support Tickets</div></div>
        <div class="stat-card"><div class="stat-val">${liveCount}</div><div class="stat-label">Live Classes Now</div></div>
        <div class="stat-card"><div class="stat-val">${state.coupons.length}</div><div class="stat-label">Discount Coupons</div></div>
        <div class="stat-card"><div class="stat-val">${state.feedback.length}</div><div class="stat-label">Public Feedback</div></div>
        <div class="stat-card"><div class="stat-val">${state.deletedAccounts.length}</div><div class="stat-label">Deleted Records</div></div>
      </div>

      <div class="card">
        <h3 class="card-title" style="margin-bottom:10px;">Quick Admin Actions (Synced with Android App)</h3>
        <div style="display:flex;gap:10px;flex-wrap:wrap;">
          <button class="btn btn-primary btn-sm" type="button" data-admin-tab="batches">+ Create Batch</button>
          <button class="btn btn-secondary btn-sm" type="button" data-admin-tab="roles">+ Add Teacher / Staff / Manager</button>
          <button class="btn btn-outline btn-sm" type="button" data-nav="teacher">Open Teacher Studio</button>
          <button class="btn btn-outline btn-sm" type="button" data-nav="privacy">Edit Privacy Policy</button>
          <button class="btn btn-outline btn-sm" type="button" data-nav="terms">Edit Terms &amp; Conditions</button>
          <button class="btn btn-outline btn-sm" type="button" data-nav="feedback">Moderate Feedback</button>
          <button class="btn btn-outline btn-sm" type="button" id="rpSyncStaffBtn">Sync Tickets &amp; Students to Staff</button>
        </div>
      </div>
    `;
  } else if (tab === "batches") {
    const editingCourse = state.courses.find((c) => c.id === state.editingCourseId) || null;
    body = `
      ${buildBatchFormHtml(esc, state.courses, editingCourse, "Admin")}
      <div class="section-head"><h3>All Batches (${state.courses.length})</h3></div>
      ${state.courses.length === 0 ? `<div class="empty"><p>No batches yet. Create your first batch above.</p></div>` : state.courses.map((c) => {
        const archived = state.archivedIds.has(c.id);
        return `
          <div class="row-item" style="flex-wrap:wrap;">
            <div class="row-item-main">
              <div class="row-title">${esc(c.title)} ${archived ? `<span class="badge live">ARCHIVED</span>` : ""} ${c.isTrending ? `<span class="badge ok">TRENDING</span>` : ""}</div>
              <div class="row-sub">${esc(c.examGoalName)} &bull; ${esc(c.priceTag)} &bull; Manager: ${esc(c.batchManagerName || "-")} (${esc(c.batchManagerEmail || "-")})</div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              <button class="btn btn-outline btn-sm" type="button" data-edit-batch="${esc(c.id)}">Edit</button>
              <button class="btn btn-outline btn-sm" type="button" data-archive-batch="${esc(c.id)}" data-archived="${archived ? "1" : "0"}">${archived ? "Restore" : "Archive"}</button>
              <button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-delete-batch="${esc(c.id)}">Delete</button>
            </div>
          </div>
        `;
      }).join("")}
    `;
  } else if (tab === "roles") {
    body = `
      <div class="card" style="margin-bottom:18px;">
        <h3 class="card-title" style="margin-bottom:12px;">Grant / Update Team Access</h3>
        <form id="rpRoleForm">
          <div class="grid-3">
            <div class="field">
              <label>Google Email *</label>
              <input class="input" name="email" type="email" maxlength="160" placeholder="member@gmail.com" required />
            </div>
            <div class="field">
              <label>Full Name *</label>
              <input class="input" name="name" maxlength="80" placeholder="Member Name" required />
            </div>
            <div class="field">
              <label>Role *</label>
              <select class="select" name="role">
                ${VALID_ROLES.map((r) => `<option value="${r.key}">${esc(r.label)}</option>`).join("")}
              </select>
            </div>
          </div>
          <div class="grid-2">
            <div class="field">
              <label>Subject / Department</label>
              <input class="input" name="subjectOrDept" maxlength="80" placeholder="Physics / Support / Operations" />
            </div>
            <div class="field">
              <label>Assigned Batch (Required for Batch Manager)</label>
              <select class="select" name="managedBatchId">
                <option value="">-- Optional / None --</option>
                ${state.courses.map((c) => `<option value="${esc(c.id)}">${esc(c.title)}</option>`).join("")}
              </select>
            </div>
          </div>
          <button class="btn btn-primary" type="submit">Save Role &amp; Sync to App</button>
        </form>
      </div>

      <div class="section-head">
        <h3>Authorized Team Members (${state.roleGrants.length})</h3>
        <button class="btn btn-outline btn-sm" type="button" id="rpSyncStaffBtn">Sync Staff Access Now</button>
      </div>
      ${state.roleGrants.length === 0 ? `<div class="empty"><p>No team roles granted yet.</p></div>` : state.roleGrants.map((g) => `
        <div class="row-item" style="flex-wrap:wrap;">
          <div class="row-item-main">
            <div class="row-title">${esc(g.name || g.email)} <span class="badge ok">${esc(roleLabel(g.role))}</span></div>
            <div class="row-sub">${esc(g.email)} &bull; ${esc(g.subjectOrDept || "-")} ${g.managedBatchTitle ? `&bull; Batch: ${esc(g.managedBatchTitle)}` : ""}</div>
          </div>
          <button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-revoke-grant="${esc(g.id)}">Remove</button>
        </div>
      `).join("")}
    `;
  } else if (tab === "students") {
    const q = (state.adminStudentSearch || "").trim().toLowerCase();
    const list = state.allStudentRecords.filter((s) =>
      !q || [s.displayName, s.email, s.phoneNumber, (s.enrolledBatches || []).join(" ")].join(" ").toLowerCase().includes(q)
    );
    body = `
      <div style="display:flex;gap:10px;flex-wrap:wrap;margin-bottom:14px;">
        <input class="input" id="rpStudentSearch" type="search" style="flex:1;min-width:220px;" placeholder="Search student name, email, phone, or batch..." value="${esc(state.adminStudentSearch || "")}" />
        <button class="btn btn-secondary btn-sm" type="button" id="rpSyncStaffBtn">Sync Students to Staff</button>
      </div>
      ${list.length === 0 ? `<div class="empty"><p>No student records found.</p></div>` : list.map((s) => {
        const isGloballyDeleted = state.deletedAccounts.some((d) => d.id === `ALL__${s.userId}`);
        const firstBatchId = Array.isArray(s.enrolledBatchIds) && s.enrolledBatchIds[0] ? s.enrolledBatchIds[0] : "";
        const sEmailLower = String(s.email || "").trim().toLowerCase();
        const isProtectedAdmin = sEmailLower === MASTER_ADMIN_EMAIL || s.userId === state.user.uid;
        return `
          <div class="card" style="margin-bottom:12px;">
            <div style="display:flex;justify-content:space-between;gap:10px;flex-wrap:wrap;align-items:flex-start;">
              <div>
                <h4 class="card-title" style="margin-bottom:2px;">${esc(s.displayName || "Student")} ${isProtectedAdmin ? `<span class="badge ok">PROTECTED ADMIN</span>` : ""} ${isGloballyDeleted ? `<span class="badge live">DELETED</span>` : ""}</h4>
                <div class="row-sub">${esc(s.email || "-")} &bull; Phone: ${esc(s.phoneNumber || "-")} &bull; Goal: ${esc(s.examGoal || "-")}</div>
                <div class="row-sub" style="margin-top:4px;">Batches (${s.enrolledBatchCount || 0}): ${esc((s.enrolledBatches || []).join(", ") || "None")}</div>
                <div class="row-sub" style="margin-top:4px;">Tests: ${s.testsAttempted || 0} &bull; Latest: ${esc(s.latestTestScore || "-")} &bull; Notes: ${s.totalStudyNotes || 0}</div>
              </div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;">
                ${isProtectedAdmin ? `<span class="badge ok">Cannot Delete</span>` : `
                  ${firstBatchId ? `<button class="btn btn-outline btn-sm" type="button" data-admin-block-student="${esc(s.userId)}" data-batch-id="${esc(firstBatchId)}">Block/Unblock</button>` : ""}
                  <button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-admin-delete-student="${esc(s.userId)}" data-student-name="${esc(s.displayName || "Student")}" data-student-email="${esc(s.email || "")}">
                    ${isGloballyDeleted ? "Deleted" : "Global Delete ID"}
                  </button>
                `}
              </div>
            </div>
          </div>
        `;
      }).join("")}
    `;
  } else if (tab === "tickets") {
    body = `
      <div class="section-head">
        <h3>All Support Tickets (${state.allSupportTickets.length})</h3>
        <button class="btn btn-outline btn-sm" type="button" id="rpSyncStaffBtn">Sync to Staff Desk</button>
      </div>
      ${state.allSupportTickets.length === 0 ? `<div class="empty"><p>No support tickets submitted yet.</p></div>` : state.allSupportTickets.map((t) => `
        <div class="card" style="margin-bottom:12px;">
          <div style="display:flex;justify-content:space-between;gap:10px;align-items:center;flex-wrap:wrap;">
            <strong>${esc(t.subject)}</strong>
            <span class="badge ${t.status === "RESOLVED" ? "ok" : t.status === "REPLIED" ? "zoom" : "live"}">${esc(t.status)}</span>
          </div>
          <div class="row-sub" style="margin:4px 0 8px;">${esc(t.studentName)} (${esc(t.studentEmail)}) &bull; ${esc(t.category)} &bull; ${esc(formatDate(t.createdAt))}</div>
          <p class="card-sub" style="margin-bottom:10px;white-space:pre-wrap;">${esc(t.message)}</p>
          <form class="rp-ticket-reply-form" data-ticket-id="${esc(t.id)}" data-collection="supportTickets">
            <div class="grid-2">
              <input class="input" name="replyText" maxlength="1500" placeholder="Type admin reply..." value="${esc(t.replyText || "")}" required />
              <div style="display:flex;gap:8px;flex-wrap:wrap;">
                <select class="select" name="status" style="width:auto;">
                  <option value="REPLIED" ${t.status === "REPLIED" ? "selected" : ""}>REPLIED</option>
                  <option value="RESOLVED" ${t.status === "RESOLVED" ? "selected" : ""}>RESOLVED</option>
                  <option value="OPEN" ${t.status === "OPEN" ? "selected" : ""}>OPEN</option>
                </select>
                <button class="btn btn-primary btn-sm" type="submit">Send Reply</button>
                <button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-delete-ticket="${esc(t.id)}">Delete</button>
              </div>
            </div>
          </form>
        </div>
      `).join("")}
    `;
  } else if (tab === "quizzes") {
    body = `
      ${buildQuizCreatorHtml(esc, state.courses, true, "", state.draftQuestions)}
      <div class="section-head"><h3>Published Tests &amp; DPPs (${state.quizzes.length})</h3></div>
      ${state.quizzes.map((q) => `
        <div class="row-item" style="flex-wrap:wrap;">
          <div class="row-item-main">
            <div class="row-title">${esc(q.title)} <span class="badge ok">${q.universal ? "ALL" : esc(q.targetBatchTitle || "Batch")}</span></div>
            <div class="row-sub">${esc(q.subject)} &bull; ${esc(q.durationMinutes)}m &bull; +${esc(q.marksPerCorrect)}/-${esc(q.negativeMark)}</div>
          </div>
          <button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-delete-quiz="${esc(q.id)}">Delete</button>
        </div>
      `).join("")}
    `;
  } else if (tab === "coupons") {
    body = `
      <div class="card" style="margin-bottom:18px;">
        <h3 class="card-title" style="margin-bottom:12px;">Create Discount Coupon</h3>
        <form id="rpCouponForm">
          <div class="grid-4">
            <div class="field">
              <label>Code *</label>
              <input class="input" name="code" maxlength="24" placeholder="SAVE20" required />
            </div>
            <div class="field">
              <label>Type</label>
              <select class="select" name="discountType">
                <option value="PERCENT">Percent (%)</option>
                <option value="FLAT_INR">Flat (₹)</option>
              </select>
            </div>
            <div class="field">
              <label>Value *</label>
              <input class="input" name="discountValue" type="number" min="1" max="100000" value="20" required />
            </div>
            <div class="field">
              <label>Target Batch *</label>
              <select class="select" name="targetBatchId" required>
                <option value="ALL">All Batches</option>
                ${state.courses.map((c) => `<option value="${esc(c.id)}">${esc(c.title)}</option>`).join("")}
              </select>
            </div>
          </div>
          <button class="btn btn-primary" type="submit">Create Coupon</button>
        </form>
      </div>
      ${state.coupons.length === 0 ? `<div class="empty"><p>No coupons created yet.</p></div>` : state.coupons.map((cp) => `
        <div class="row-item" style="flex-wrap:wrap;">
          <div class="row-item-main">
            <div class="row-title"><code>${esc(cp.code)}</code> <span class="badge ${cp.active ? "ok" : "neutral"}">${cp.active ? "ACTIVE" : "PAUSED"}</span></div>
            <div class="row-sub">${cp.discountType === "PERCENT" ? `${cp.discountValue}% OFF` : `₹${cp.discountValue} OFF`} &bull; Batch: ${esc(cp.targetBatchTitle)}</div>
          </div>
          <div style="display:flex;gap:8px;">
            <button class="btn btn-outline btn-sm" type="button" data-toggle-coupon="${esc(cp.id)}" data-active="${cp.active ? "1" : "0"}">${cp.active ? "Pause" : "Activate"}</button>
            <button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-delete-coupon="${esc(cp.id)}">Delete</button>
          </div>
        </div>
      `).join("")}
    `;
  } else if (tab === "logs") {
    body = `
      <div class="section-head"><h3>Deleted Student Accounts (${state.deletedAccounts.length})</h3></div>
      ${state.deletedAccounts.length === 0 ? `<div class="empty" style="padding:20px;"><p>No deleted student accounts.</p></div>` : state.deletedAccounts.map((d) => `
        <div class="row-item" style="flex-wrap:wrap;">
          <div class="row-item-main">
            <div class="row-title">${esc(d.studentName)} <span class="badge live">${esc(d.scope)}</span></div>
            <div class="row-sub">${esc(d.studentEmail)} &bull; By ${esc(d.deletedByRole)} &bull; Reason: ${esc(d.reason || "-")}</div>
          </div>
          <button class="btn btn-outline btn-sm" type="button" data-restore-deleted="${esc(d.id)}">Restore</button>
        </div>
      `).join("")}
      <div class="section-head"><h3>Manager Activity Logs (${state.managerLogs.length})</h3></div>
      ${state.managerLogs.length === 0 ? `<div class="empty" style="padding:20px;"><p>No activity logs yet.</p></div>` : state.managerLogs.map((l) => `
        <div class="row-item">
          <div class="row-item-main">
            <div class="row-title">${esc(l.actionType)} — ${esc(l.studentName)}</div>
            <div class="row-sub">${esc(l.batchTitle)} &bull; By ${esc(l.actorName)} (${esc(l.actorRole)}) &bull; ${esc(l.reason || "-")} &bull; ${esc(formatDate(l.createdAt))}</div>
          </div>
          <button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-delete-log="${esc(l.id)}">Delete</button>
        </div>
      `).join("")}
    `;
  } else if (tab === "settings") {
    const h = state.helpline || {};
    const g = state.gatewayConfig || {};
    body = `
      <div class="grid-2" style="align-items:start;">
        <div class="card">
          <h3 class="card-title" style="margin-bottom:12px;">Support Helpline Config</h3>
          <form id="rpHelplineForm">
            <div class="field"><label>Phone Number</label><input class="input" name="phoneNumber" maxlength="24" value="${esc(h.phoneNumber || "")}" placeholder="+91 9876543210" /></div>
            <div class="field"><label>Support Hours</label><input class="input" name="supportHours" maxlength="80" value="${esc(h.supportHours || "")}" placeholder="9 AM – 8 PM IST" /></div>
            <div class="field"><label>Support Note</label><input class="input" name="supportNote" maxlength="160" value="${esc(h.supportNote || "")}" placeholder="Official student helpline" /></div>
            <button class="btn btn-primary btn-sm" type="submit">Save Helpline</button>
          </form>
        </div>

        <div class="card">
          <h3 class="card-title" style="margin-bottom:12px;">Razorpay Gateway (Public Key Only)</h3>
          <form id="rpGatewayForm">
            <div class="field"><label>Razorpay Public Key ID *</label><input class="input" name="publicKeyId" maxlength="80" value="${esc(g.publicKeyId || "")}" placeholder="rzp_live_... or rzp_test_..." required /></div>
            <div class="field"><label>Backend Base URL (HTTPS)</label><input class="input" name="backendBaseUrl" maxlength="240" value="${esc(g.backendBaseUrl || "")}" placeholder="https://..." /></div>
            <div class="field"><label>Server Secret Note</label><input class="input" name="serverSecretNote" maxlength="160" value="${esc(g.serverSecretNote || "Secret stored securely server-side")}" /></div>
            <button class="btn btn-primary btn-sm" type="submit">Save Gateway</button>
          </form>
        </div>
      </div>

      <div class="card" style="margin-top:18px;">
        <h3 class="card-title" style="margin-bottom:12px;">Send Batch Announcement / Notification</h3>
        <form id="rpNotifForm" data-sender-role="Master Admin">
          <div class="grid-3">
            <div class="field">
              <label>Batch *</label>
              <select class="select" name="batchId" required>
                ${state.courses.map((c) => `<option value="${esc(c.id)}">${esc(c.title)}</option>`).join("")}
              </select>
            </div>
            <div class="field">
              <label>Category</label>
              <select class="select" name="category">
                ${NOTIF_CATEGORIES.map((nc) => `<option value="${nc.key}">${esc(nc.label)}</option>`).join("")}
              </select>
            </div>
            <div class="field">
              <label>Title *</label>
              <input class="input" name="title" maxlength="120" placeholder="Class Rescheduled / Important" required />
            </div>
          </div>
          <div class="field">
            <label>Message *</label>
            <textarea class="textarea" name="message" maxlength="1000" required placeholder="Write notification message for students..."></textarea>
          </div>
          <button class="btn btn-primary btn-sm" type="submit">Send Notification Live</button>
        </form>
      </div>
    `;
  }

  return `
    <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:12px;">
      <div>
        <span class="badge live">Master Admin Console</span>
        <div class="row-sub" style="margin-top:4px;">Every change here syncs instantly with the Kolistefre AI School Android app.</div>
      </div>
    </div>
    ${tabBar}
    ${body}
  `;
}

export function renderTeacherStudio(ctx) {
  const { state, esc, formatDate } = ctx;
  const tab = state.teacherTab || "live";
  const tabs = [
    { key: "live", label: `Live Classes (${state.liveSessions.length})` },
    { key: "notes", label: `Class Notes (${state.liveClassNotes.length})` },
    { key: "polls", label: `Polls (${state.livePolls.length})` },
    { key: "quizzes", label: "Create Test / DPP" },
  ];

  let body = "";
  if (tab === "live") {
    body = `
      <div class="card" style="margin-bottom:18px;">
        <h3 class="card-title" style="margin-bottom:12px;">Start New Live Class / Upload Lecture</h3>
        <form id="rpLiveForm">
          <div class="grid-3">
            <div class="field">
              <label>Batch *</label>
              <select class="select" name="batchId" required>
                ${state.courses.map((c) => `<option value="${esc(c.id)}">${esc(c.title)}</option>`).join("")}
              </select>
            </div>
            <div class="field">
              <label>Lecture Title *</label>
              <input class="input" name="title" maxlength="140" placeholder="e.g., Electrostatics Lecture 04" required />
            </div>
            <div class="field">
              <label>Subject *</label>
              <input class="input" name="subject" maxlength="60" value="Physics" required />
            </div>
          </div>
          <div class="grid-2">
            <div class="field">
              <label>Zoom / Direct Video / MP3 URL (YouTube disabled)</label>
              <input class="input" name="videoUrl" maxlength="1000" placeholder="https://zoom.us/j/... or https://.../lecture.mp4" />
            </div>
            <div class="field">
              <label>Status</label>
              <select class="select" name="status">
                <option value="LIVE">LIVE NOW</option>
                <option value="ENDED">Recorded / Ended</option>
              </select>
            </div>
          </div>
          <div class="grid-2">
            <div class="field"><label>Board Formula (Optional)</label><input class="input" name="boardFormula" maxlength="300" placeholder="F = qE" /></div>
            <div class="field"><label>Board Note (Optional)</label><input class="input" name="boardNote" maxlength="1500" placeholder="Key instructions for class..." /></div>
          </div>
          <button class="btn btn-primary" type="submit">Publish Class Live</button>
        </form>
      </div>

      ${state.liveSessions.map((s) => `
        <div class="card" style="margin-bottom:12px;">
          <div style="display:flex;justify-content:space-between;gap:10px;flex-wrap:wrap;align-items:center;">
            <div>
              <strong>${esc(s.title)}</strong> <span class="badge ${s.status === "LIVE" ? "live" : "neutral"}">${esc(s.status)}</span>
              <div class="row-sub">${esc(s.batchTitle)} &bull; ${esc(s.subject)} &bull; ${esc(formatDate(s.startedAtMillis))}</div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              <button class="btn btn-secondary btn-sm" type="button" data-open-session="${esc(s.id)}">Open Classroom</button>
              <button class="btn btn-outline btn-sm" type="button" data-toggle-session-status="${esc(s.id)}" data-status="${esc(s.status)}">${s.status === "LIVE" ? "End Live" : "Re-open Live"}</button>
              <button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-delete-session="${esc(s.id)}">Delete</button>
            </div>
          </div>
        </div>
      `).join("")}
    `;
  } else if (tab === "notes") {
    body = `
      <div class="card" style="margin-bottom:18px;">
        <h3 class="card-title" style="margin-bottom:12px;">Publish Post-Live Class Note</h3>
        <form id="rpClassNoteForm">
          <div class="grid-2">
            <div class="field">
              <label>Session *</label>
              <select class="select" name="sessionId" required>
                ${state.liveSessions.map((s) => `<option value="${esc(s.id)}">${esc(s.title)} (${esc(s.batchTitle)})</option>`).join("")}
              </select>
            </div>
            <div class="field">
              <label>Note Title *</label>
              <input class="input" name="noteTitle" maxlength="140" placeholder="Summary Notes" required />
            </div>
          </div>
          <div class="field"><label>Note Content *</label><textarea class="textarea" name="noteContent" maxlength="4000" required></textarea></div>
          <div class="field"><label>Key Takeaways</label><input class="input" name="keyTakeaways" maxlength="1500" placeholder="Important formulas & tips" /></div>
          <button class="btn btn-primary btn-sm" type="submit">Publish Class Note</button>
        </form>
      </div>
      ${state.liveClassNotes.map((n) => `
        <div class="row-item">
          <div class="row-item-main">
            <div class="row-title">${esc(n.noteTitle)} <span class="badge ok">${esc(n.batchTitle)}</span></div>
            <div class="row-sub">${esc(n.sessionTitle)} &bull; ${esc(n.teacherName)}</div>
          </div>
          <button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-delete-class-note="${esc(n.id)}">Delete</button>
        </div>
      `).join("")}
    `;
  } else if (tab === "polls") {
    body = `
      <div class="card" style="margin-bottom:18px;">
        <h3 class="card-title" style="margin-bottom:12px;">Create Live Poll</h3>
        <form id="rpPollForm">
          <div class="field">
            <label>Live Session *</label>
            <select class="select" name="sessionId" required>
              ${state.liveSessions.map((s) => `<option value="${esc(s.id)}">${esc(s.title)} (${esc(s.batchTitle)})</option>`).join("")}
            </select>
          </div>
          <div class="field"><label>Poll Question *</label><input class="input" name="question" maxlength="240" required /></div>
          <div class="grid-2">
            <div class="field"><label>Option 1 *</label><input class="input" name="opt0" maxlength="100" required /></div>
            <div class="field"><label>Option 2 *</label><input class="input" name="opt1" maxlength="100" required /></div>
            <div class="field"><label>Option 3</label><input class="input" name="opt2" maxlength="100" /></div>
            <div class="field"><label>Option 4</label><input class="input" name="opt3" maxlength="100" /></div>
          </div>
          <button class="btn btn-primary btn-sm" type="submit">Launch Poll</button>
        </form>
      </div>
      ${state.allPolls.map((p) => `
        <div class="row-item">
          <div class="row-item-main">
            <div class="row-title">${esc(p.question)} <span class="badge ${p.active ? "ok" : "neutral"}">${p.active ? "ACTIVE" : "CLOSED"}</span></div>
            <div class="row-sub">${esc(p.batchTitle)}</div>
          </div>
          <div style="display:flex;gap:8px;">
            <button class="btn btn-outline btn-sm" type="button" data-toggle-poll="${esc(p.id)}" data-active="${p.active ? "1" : "0"}">${p.active ? "Close" : "Reopen"}</button>
            <button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-delete-poll="${esc(p.id)}">Delete</button>
          </div>
        </div>
      `).join("")}
    `;
  } else {
    body = buildQuizCreatorHtml(esc, state.courses, state.isMasterAdmin || state.isStaff, state.courses[0]?.id || "", state.draftQuestions);
  }

  return `
    <div class="chip-row" style="margin-bottom:16px;">
      ${tabs.map((t) => `<button class="chip ${tab === t.key ? "active" : ""}" type="button" data-teacher-tab="${t.key}">${esc(t.label)}</button>`).join("")}
    </div>
    ${body}
  `;
}

export function renderStaffDesk(ctx) {
  const { state, esc, formatDate } = ctx;
  const tab = state.staffTab || "tickets";
  const tickets = state.isMasterAdmin ? state.allSupportTickets : state.staffSupportTickets;
  const students = state.isMasterAdmin ? state.allStudentRecords : state.staffStudentRecords;
  const colName = state.isMasterAdmin ? "supportTickets" : "staffSupportTickets";

  let body = "";
  if (tab === "tickets") {
    body = tickets.length === 0 ? `<div class="empty"><p>No support tickets assigned yet.</p></div>` : tickets.map((t) => `
      <div class="card" style="margin-bottom:12px;">
        <div style="display:flex;justify-content:space-between;gap:10px;align-items:center;">
          <strong>${esc(t.subject)}</strong>
          <span class="badge ${t.status === "RESOLVED" ? "ok" : "live"}">${esc(t.status)}</span>
        </div>
        <div class="row-sub" style="margin:4px 0 8px;">${esc(t.studentName)} &bull; ${esc(t.category)} &bull; ${esc(formatDate(t.createdAt))}</div>
        <p class="card-sub" style="margin-bottom:10px;">${esc(t.message)}</p>
        <form class="rp-ticket-reply-form" data-ticket-id="${esc(t.id)}" data-collection="${colName}">
          <div class="grid-2">
            <input class="input" name="replyText" maxlength="1500" placeholder="Reply to student..." value="${esc(t.replyText || "")}" required />
            <div style="display:flex;gap:8px;">
              <select class="select" name="status" style="width:auto;">
                <option value="REPLIED">REPLIED</option>
                <option value="RESOLVED">RESOLVED</option>
              </select>
              <button class="btn btn-primary btn-sm" type="submit">Send Reply</button>
            </div>
          </div>
        </form>
      </div>
    `).join("");
  } else if (tab === "students") {
    body = students.length === 0 ? `<div class="empty"><p>No student records synced yet.</p></div>` : students.map((s) => `
      <div class="row-item">
        <div class="row-item-main">
          <div class="row-title">${esc(s.displayName)}</div>
          <div class="row-sub">${esc(s.email)} &bull; ${esc(s.phoneNumber || "-")} &bull; Batches: ${esc((s.enrolledBatches || []).join(", ") || "None")}</div>
        </div>
        <span class="badge ok">${s.testsAttempted || 0} Tests</span>
      </div>
    `).join("");
  } else if (tab === "batches") {
    body = buildBatchFormHtml(esc, state.courses, null, state.isMasterAdmin ? "Admin" : "Staff");
  } else {
    body = buildQuizCreatorHtml(esc, state.courses, true, "", state.draftQuestions);
  }

  return `
    <div class="chip-row" style="margin-bottom:16px;">
      <button class="chip ${tab === "tickets" ? "active" : ""}" type="button" data-staff-tab="tickets">Support Tickets (${tickets.length})</button>
      <button class="chip ${tab === "students" ? "active" : ""}" type="button" data-staff-tab="students">Students (${students.length})</button>
      <button class="chip ${tab === "batches" ? "active" : ""}" type="button" data-staff-tab="batches">Create Batch</button>
      <button class="chip ${tab === "quizzes" ? "active" : ""}" type="button" data-staff-tab="quizzes">Create Test / DPP</button>
    </div>
    ${body}
  `;
}

export function renderBatchManagerPanel(ctx) {
  const { state, esc, formatDate } = ctx;
  const managedId = state.managedBatchId || state.courses[0]?.id || "";
  const managedCourse = state.courses.find((c) => c.id === managedId);
  const managedTitle = managedCourse?.title || state.managedBatchTitle || managedId;
  const team = state.batchTeam.filter((m) => !managedId || m.batchId === managedId || state.isMasterAdmin);
  const students = state.batchStudentRecords.filter((s) => !managedId || s.batchId === managedId || state.isMasterAdmin);
  const notifs = state.batchNotifications.filter((n) => !managedId || n.batchId === managedId || state.isMasterAdmin);

  return `
    <div class="card" style="margin-bottom:18px;">
      <span class="badge zoom">Batch Manager Console</span>
      <h2 style="margin:8px 0 4px;font-size:22px;font-weight:800;">${esc(managedTitle || "Your Managed Batch")}</h2>
      <p class="card-sub">Send announcements, manage your batch team, and view enrolled students.</p>
    </div>

    <div class="grid-2" style="align-items:start;">
      <div class="card">
        <h3 class="card-title" style="margin-bottom:12px;">Send Batch Notification</h3>
        <form id="rpNotifForm" data-sender-role="${state.isMasterAdmin ? "Master Admin" : "Batch Manager"}">
          <input type="hidden" name="batchId" value="${esc(managedId)}" />
          <div class="field">
            <label>Category</label>
            <select class="select" name="category">
              ${NOTIF_CATEGORIES.map((nc) => `<option value="${nc.key}">${esc(nc.label)}</option>`).join("")}
            </select>
          </div>
          <div class="field"><label>Title *</label><input class="input" name="title" maxlength="120" required /></div>
          <div class="field"><label>Message *</label><textarea class="textarea" name="message" maxlength="1000" required></textarea></div>
          <button class="btn btn-primary btn-sm" type="submit" ${!managedId ? "disabled" : ""}>Send to Batch Students</button>
        </form>
      </div>

      <div class="card">
        <h3 class="card-title" style="margin-bottom:12px;">Add Batch Team Member</h3>
        <form id="rpBmTeamForm" data-batch-id="${esc(managedId)}" data-batch-title="${esc(managedTitle)}">
          <div class="field"><label>Google Email *</label><input class="input" name="email" type="email" maxlength="160" required /></div>
          <div class="grid-2">
            <div class="field"><label>Name *</label><input class="input" name="name" maxlength="80" required /></div>
            <div class="field">
              <label>Role</label>
              <select class="select" name="role">
                <option value="TEACHER">Teacher</option>
                <option value="STAFF">Staff</option>
                <option value="TEACHER_AND_STAFF">Teacher &amp; Staff</option>
                <option value="STUDENT_DATA_VIEWER">Student Data Viewer</option>
              </select>
            </div>
          </div>
          <div class="field"><label>Subject / Duty *</label><input class="input" name="subjectOrDept" maxlength="80" placeholder="Physics / Support" required /></div>
          <button class="btn btn-primary btn-sm" type="submit" ${!managedId ? "disabled" : ""}>Assign to Batch</button>
        </form>
      </div>
    </div>

    <div class="section-head"><h3>Batch Team (${team.length})</h3></div>
    ${team.length === 0 ? `<div class="empty" style="padding:18px;"><p>No team members assigned yet.</p></div>` : team.map((m) => {
      const mEmail = String(m.memberEmail || "").trim().toLowerCase();
      const isProtected = !state.isMasterAdmin && (mEmail === MASTER_ADMIN_EMAIL || hasStaffRole(m.memberRole));
      return `
      <div class="row-item">
        <div class="row-item-main">
          <div class="row-title">${esc(m.memberName)} <span class="badge ok">${esc(roleLabel(m.memberRole))}</span></div>
          <div class="row-sub">${esc(m.memberEmail)} &bull; ${esc(m.assignedSubject)}</div>
        </div>
        ${isProtected
          ? `<span class="badge neutral">Admin Only</span>`
          : `<button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-delete-team="${esc(m.id)}" data-email="${esc(m.memberEmail)}" data-role="${esc(m.memberRole)}">Remove</button>`}
      </div>`;
    }).join("")}

    <div class="section-head"><h3>Batch Students (${students.length})</h3></div>
    ${students.length === 0 ? `<div class="empty" style="padding:18px;"><p>No students synced for this batch yet.</p></div>` : students.map((s) => {
      const sEmail = String(s.email || "").trim().toLowerCase();
      const isProtected = sEmail === MASTER_ADMIN_EMAIL;
      return `
      <div class="row-item" style="flex-wrap:wrap;">
        <div class="row-item-main">
          <div class="row-title">${esc(s.displayName)} <span class="badge neutral">Roll: ${esc(s.rollNumber)}</span></div>
          <div class="row-sub">${esc(s.email)} &bull; ${esc(s.phoneNumber || "-")} &bull; Tests: ${s.testsAttempted || 0}</div>
        </div>
        ${isProtected
          ? `<span class="badge ok">Protected Admin</span>`
          : `<button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-bm-remove-student="${esc(s.studentUid)}" data-batch-id="${esc(s.batchId)}" data-batch-title="${esc(s.batchTitle)}" data-student-name="${esc(s.displayName)}" data-student-email="${esc(s.email)}">Remove from Batch</button>`}
      </div>`;
    }).join("")}

    <div class="section-head"><h3>Sent Notifications (${notifs.length})</h3></div>
    ${notifs.map((n) => `
      <div class="row-item">
        <div class="row-item-main">
          <div class="row-title">${esc(n.title)} <span class="badge neutral">${esc(n.category)}</span></div>
          <div class="row-sub">${esc(n.message)} &bull; ${esc(formatDate(n.createdAt))}</div>
        </div>
        <button class="btn btn-outline btn-sm feedback-delete-btn" type="button" data-delete-notif="${esc(n.id)}">Delete</button>
      </div>
    `).join("")}
  `;
}

export function renderStudentDataPanel(ctx) {
  const { state, esc } = ctx;
  const rows = state.isMasterAdmin ? state.allStudentRecords : [...state.batchStudentRecords, ...state.staffStudentRecords];
  const seen = new Set();
  const unique = rows.filter((r) => {
    const key = r.id || r.userId || r.studentUid;
    if (!key || seen.has(key)) return false;
    seen.add(key);
    return true;
  });
  return `
    <div class="card" style="margin-bottom:14px;">
      <span class="badge ok">Read-Only Directory</span>
      <h2 style="margin:8px 0 4px;font-size:22px;font-weight:800;">Student Data Viewer</h2>
      <p class="card-sub">View authorized learner profiles, roll numbers, and academic progress synced from Android.</p>
    </div>
    ${unique.length === 0 ? `<div class="empty"><p>No student records authorized for your email yet.</p></div>` : unique.map((s) => `
      <div class="row-item">
        <div class="row-item-main">
          <div class="row-title">${esc(s.displayName || "Student")} ${s.rollNumber ? `<span class="badge neutral">Roll: ${esc(s.rollNumber)}</span>` : ""}</div>
          <div class="row-sub">${esc(s.email || "-")} &bull; Phone: ${esc(s.phoneNumber || "-")} &bull; Goal: ${esc(s.examGoal || "-")}</div>
        </div>
        <span class="badge ok">${s.testsAttempted || 0} Tests</span>
      </div>
    `).join("")}
  `;
}

// ---------------- Event Binder ----------------

export function bindRolePanelEvents(ctx) {
  const { db, state, toast, render, openModal, closeModal, selectSession, navigate } = ctx;

  // Sub-tabs
  document.querySelectorAll("[data-admin-tab]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.adminTab = btn.dataset.adminTab;
      render();
    });
  });
  document.querySelectorAll("[data-teacher-tab]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.teacherTab = btn.dataset.teacherTab;
      render();
    });
  });
  document.querySelectorAll("[data-staff-tab]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.staffTab = btn.dataset.staffTab;
      render();
    });
  });

  // Search students
  const studentSearch = document.getElementById("rpStudentSearch");
  studentSearch?.addEventListener("input", () => {
    state.adminStudentSearch = studentSearch.value;
    const pos = studentSearch.selectionStart;
    render();
    const next = document.getElementById("rpStudentSearch");
    if (next) {
      next.focus();
      try { next.setSelectionRange(pos, pos); } catch {}
    }
  });

  // Batch create / update
  document.getElementById("cancelEditBatchBtn")?.addEventListener("click", () => {
    state.editingCourseId = null;
    render();
  });
  document.querySelectorAll("[data-edit-batch]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.editingCourseId = btn.dataset.editBatch;
      render();
      window.scrollTo({ top: 0, behavior: "smooth" });
    });
  });
  document.getElementById("rpBatchForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.currentTarget);
    const editId = e.currentTarget.dataset.editId;
    const roleTag = e.currentTarget.dataset.roleTag === "Admin" ? "Admin" : "Staff";
    const managerEmail = String(fd.get("batchManagerEmail") || "").trim().toLowerCase();
    if (!isValidEmail(managerEmail)) {
      toast("Enter a valid Batch Manager email.");
      return;
    }
    const courseId = editId || safeId(`batch_${Date.now()}_${Math.random().toString(36).slice(2, 5)}`);
    const payload = {
      title: String(fd.get("title") || "").trim().slice(0, 120),
      subtitle: String(fd.get("subtitle") || "").trim().slice(0, 600),
      examGoalName: String(fd.get("examGoalName") || "IIT_JEE"),
      startDate: String(fd.get("startDate") || "Launched Today").trim().slice(0, 80),
      priceTag: String(fd.get("priceTag") || "Free").trim().slice(0, 40),
      originalPriceTag: String(fd.get("originalPriceTag") || "").trim().slice(0, 40),
      subjectsCsv: String(fd.get("subjectsCsv") || "Physics").trim().slice(0, 200),
      facultyName: String(fd.get("facultyName") || "Faculty").trim().slice(0, 80),
      facultySubject: String(fd.get("facultySubject") || "Physics").trim().slice(0, 60),
      coverImageUri: String(fd.get("coverImageUri") || "").trim().slice(0, 245000),
      isTrending: fd.get("isTrending") === "on",
      tagLabel: String(fd.get("tagLabel") || "COURSE").trim().toUpperCase().slice(0, 32),
      batchManagerName: String(fd.get("batchManagerName") || "").trim().slice(0, 80),
      batchManagerEmail: managerEmail,
      createdByRole: roleTag,
      createdByUid: state.user.uid,
      createdByEmail: String(state.user.email || "").trim().toLowerCase().slice(0, 160),
      updatedAt: serverTimestamp(),
    };
    try {
      if (editId) {
        await updateDoc(doc(db, "courses", courseId), payload);
        toast("Batch updated live!");
      } else {
        await setDoc(doc(db, "courses", courseId), { ...payload, createdAt: serverTimestamp() });
        toast("Batch published live!");
      }
      state.editingCourseId = null;
      render();
    } catch (err) {
      toast(err?.message || "Could not save batch.");
    }
  });

  document.querySelectorAll("[data-archive-batch]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const id = btn.dataset.archiveBatch;
      const isArchived = btn.dataset.archived === "1";
      const course = state.courses.find((c) => c.id === id);
      try {
        if (isArchived) {
          await deleteDoc(doc(db, "archivedBatches", id));
          toast("Batch restored!");
        } else {
          await setDoc(doc(db, "archivedBatches", id), {
            batchId: id,
            title: String(course?.title || id).slice(0, 120),
            archivedByUid: state.user.uid,
            archivedByEmail: String(state.user.email || "").toLowerCase(),
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          });
          toast("Batch archived!");
        }
      } catch (err) {
        toast(err?.message || "Could not update archive status.");
      }
    });
  });

  document.querySelectorAll("[data-delete-batch]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      if (!confirm("Permanently delete this batch from Android & Web?")) return;
      try {
        await deleteDoc(doc(db, "courses", btn.dataset.deleteBatch));
        toast("Batch deleted.");
      } catch (err) {
        toast(err?.message || "Could not delete batch.");
      }
    });
  });

  // Roles (Master Admin)
  document.getElementById("rpRoleForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.currentTarget);
    const managedBatchId = String(fd.get("managedBatchId") || "");
    const course = state.courses.find((c) => c.id === managedBatchId);
    try {
      await upsertRoleEverywhere(db, state.user, {
        email: fd.get("email"),
        name: fd.get("name"),
        role: fd.get("role"),
        subjectOrDept: fd.get("subjectOrDept"),
        managedBatchId,
        managedBatchTitle: course?.title || "",
        isMasterAdmin: state.isMasterAdmin,
      });
      toast("Role saved & synced to Android app!");
      e.currentTarget.reset();
    } catch (err) {
      toast(err?.message || "Could not save role.");
    }
  });

  document.querySelectorAll("[data-revoke-grant]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const g = state.roleGrants.find((x) => x.id === btn.dataset.revokeGrant);
      if (!g || !confirm(`Remove ${g.email} from team access?`)) return;
      try {
        await revokeRoleEverywhere(db, g, state.isMasterAdmin);
        toast("Access revoked.");
      } catch (err) {
        toast(err?.message || "Could not revoke role.");
      }
    });
  });

  document.getElementById("rpSyncStaffBtn")?.addEventListener("click", async () => {
    try {
      const res = await syncAllStaffTicketsAndStudents(db, state);
      toast(`Synced ${res.tSynced} tickets & ${res.sSynced} students to ${res.staffCount} staff.`);
    } catch (err) {
      toast(err?.message || "Sync failed.");
    }
  });

  // Batch Manager team add/remove
  document.getElementById("rpBmTeamForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.currentTarget);
    const batchId = e.currentTarget.dataset.batchId;
    const batchTitle = e.currentTarget.dataset.batchTitle;
    try {
      await upsertRoleEverywhere(db, state.user, {
        email: fd.get("email"),
        name: fd.get("name"),
        role: fd.get("role"),
        subjectOrDept: fd.get("subjectOrDept"),
        managedBatchId: batchId,
        managedBatchTitle: batchTitle,
        managerEmail: state.user.email,
        isMasterAdmin: state.isMasterAdmin,
      });
      toast("Team member assigned!");
      e.currentTarget.reset();
    } catch (err) {
      toast(err?.message || "Could not assign team member.");
    }
  });

  document.querySelectorAll("[data-delete-team]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const role = String(btn.dataset.role || "");
      const emailLower = String(btn.dataset.email || "").trim().toLowerCase();
      if (emailLower === MASTER_ADMIN_EMAIL) {
        toast("Master Admin can never be removed.");
        return;
      }
      if (!state.isMasterAdmin && (hasStaffRole(role) || role === "BATCH_MANAGER")) {
        toast("Only Master Admin can remove Staff or Batch Manager data.");
        return;
      }
      if (!confirm("Remove this member from the batch team?")) return;
      try {
        await deleteDoc(doc(db, "batchTeamAssignments", btn.dataset.deleteTeam));
        if (isValidEmail(emailLower)) {
          await deleteDoc(doc(db, "teacherAccessEmails", emailLower)).catch(() => {});
          if (state.isMasterAdmin) {
            await deleteDoc(doc(db, "staffAccessEmails", emailLower)).catch(() => {});
          }
          const gid = await grantDocIdForEmail(emailLower);
          await deleteDoc(doc(db, "roleGrants", gid)).catch(() => {});
        }
        toast("Member removed.");
      } catch (err) {
        toast(err?.message || "Could not remove member.");
      }
    });
  });

  // Student block/delete (Admin)
  document.querySelectorAll("[data-admin-block-student]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const uid = btn.dataset.adminBlockStudent;
      const batchId = btn.dataset.batchId;
      const student = state.allStudentRecords.find((s) => s.userId === uid);
      const course = state.courses.find((c) => c.id === batchId);
      const rId = `${batchId}__${uid}`;
      try {
        const ref = doc(db, "batchStudentRestrictions", rId);
        const snap = await getDoc(ref);
        const nextBlocked = snap.exists() ? !snap.data().blocked : true;
        if (snap.exists()) {
          await updateDoc(ref, {
            blocked: nextBlocked,
            blockedByRole: "Master Admin",
            blockedByEmail: String(state.user.email || "").toLowerCase(),
            updatedByUid: state.user.uid,
            updatedAt: serverTimestamp(),
          });
        } else {
          await setDoc(ref, {
            batchId,
            batchTitle: String(course?.title || batchId).slice(0, 120),
            studentUid: uid,
            studentName: String(student?.displayName || "Student").slice(0, 80),
            studentEmail: String(student?.email || "").slice(0, 160),
            rollNumber: "",
            batchManagerEmail: isValidEmail(course?.batchManagerEmail) ? course.batchManagerEmail.toLowerCase() : "",
            adminApprovedRemoval: nextBlocked,
            adminDirectiveNote: nextBlocked ? "Blocked by Master Admin" : "Unblocked",
            blocked: nextBlocked,
            blockedByRole: "Master Admin",
            blockedByEmail: String(state.user.email || "").toLowerCase(),
            updatedByUid: state.user.uid,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          });
        }
        toast(nextBlocked ? "Student blocked in batch." : "Student unblocked.");
      } catch (err) {
        toast(err?.message || "Could not update block status.");
      }
    });
  });

  document.querySelectorAll("[data-admin-delete-student]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const uid = btn.dataset.adminDeleteStudent;
      const name = btn.dataset.studentName || "Student";
      const email = String(btn.dataset.studentEmail || "").trim().toLowerCase();
      if (uid === state.user.uid || email === MASTER_ADMIN_EMAIL) {
        toast("Master Admin data is permanently protected and can never be deleted.");
        return;
      }
      if (!confirm(`Globally mark ${name}'s ID as deleted/banned across app & web?`)) return;
      try {
        await setDoc(doc(db, "deletedStudentAccounts", `ALL__${uid}`), {
          scope: "GLOBAL",
          studentUid: uid,
          studentName: name.slice(0, 80),
          studentEmail: email.slice(0, 160),
          batchId: "",
          batchTitle: "",
          deletedByRole: "Master Admin",
          deletedByEmail: String(state.user.email || "").toLowerCase(),
          reason: "Deleted by Master Admin from Web Portal",
          updatedByUid: state.user.uid,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
        toast("Student marked as deleted globally.");
      } catch (err) {
        toast(err?.message || "Could not delete student.");
      }
    });
  });

  document.querySelectorAll("[data-bm-remove-student]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const uid = btn.dataset.bmRemoveStudent;
      const batchId = btn.dataset.batchId;
      const batchTitle = btn.dataset.batchTitle || batchId;
      const name = btn.dataset.studentName || "Student";
      const email = String(btn.dataset.studentEmail || "").trim().toLowerCase();
      if (email === MASTER_ADMIN_EMAIL) {
        toast("Master Admin data is permanently protected and can never be removed.");
        return;
      }
      if (!confirm(`Remove ${name} from ${batchTitle}?`)) return;
      try {
        const dId = `${batchId}__${uid}`;
        await setDoc(doc(db, "deletedStudentAccounts", dId), {
          scope: "BATCH",
          studentUid: uid,
          studentName: name.slice(0, 80),
          studentEmail: email.slice(0, 160),
          batchId,
          batchTitle: batchTitle.slice(0, 120),
          deletedByRole: state.isMasterAdmin ? "Master Admin" : "Batch Manager",
          deletedByEmail: String(state.user.email || "").toLowerCase(),
          reason: "Removed from batch",
          updatedByUid: state.user.uid,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
        await deleteDoc(doc(db, "batchStudentRecords", dId)).catch(() => {});
        await setDoc(doc(db, "managerActivityLogs", safeId(`log_${Date.now()}`)), {
          actionType: "DELETE_STUDENT",
          actorRole: state.isMasterAdmin ? "Master Admin" : "Batch Manager",
          actorEmail: String(state.user.email || "").toLowerCase(),
          actorName: String(state.profile?.displayName || state.user.displayName || "Manager").slice(0, 80),
          actorUid: state.user.uid,
          batchId,
          batchTitle: batchTitle.slice(0, 120),
          studentUid: uid,
          studentName: name.slice(0, 80),
          studentEmail: email.slice(0, 160),
          reason: "Removed from batch via web portal",
          createdAt: serverTimestamp(),
        });
        toast("Student removed & logged.");
      } catch (err) {
        toast(err?.message || "Could not remove student.");
      }
    });
  });

  document.querySelectorAll("[data-restore-deleted]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await deleteDoc(doc(db, "deletedStudentAccounts", btn.dataset.restoreDeleted));
        toast("Account restored!");
      } catch (err) {
        toast(err?.message || "Could not restore.");
      }
    });
  });

  document.querySelectorAll("[data-delete-log]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await deleteDoc(doc(db, "managerActivityLogs", btn.dataset.deleteLog));
        toast("Log removed.");
      } catch (err) {
        toast(err?.message || "Could not delete log.");
      }
    });
  });

  // Ticket replies (Admin & Staff)
  document.querySelectorAll(".rp-ticket-reply-form").forEach((form) => {
    form.addEventListener("submit", async (e) => {
      e.preventDefault();
      const tid = form.dataset.ticketId;
      const col = form.dataset.collection || "supportTickets";
      const fd = new FormData(form);
      try {
        await updateDoc(doc(db, col, tid), {
          replyText: String(fd.get("replyText") || "").trim().slice(0, 1500),
          status: String(fd.get("status") || "REPLIED"),
          repliedByName: String(state.profile?.displayName || state.user.displayName || state.roleLabel).slice(0, 80),
          repliedByRole: state.isMasterAdmin ? "Admin" : "Staff",
          repliedByEmail: String(state.user.email || "").toLowerCase().slice(0, 160),
          updatedAt: serverTimestamp(),
        });
        toast("Reply sent & synced!");
      } catch (err) {
        toast(err?.message || "Could not reply.");
      }
    });
  });

  document.querySelectorAll("[data-delete-ticket]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      if (!confirm("Delete this support ticket?")) return;
      try {
        await deleteDoc(doc(db, "supportTickets", btn.dataset.deleteTicket));
        await deleteDoc(doc(db, "staffSupportTickets", btn.dataset.deleteTicket)).catch(() => {});
        toast("Ticket deleted.");
      } catch (err) {
        toast(err?.message || "Could not delete ticket.");
      }
    });
  });

  // Quiz creator & dynamic questions
  const syncDraftFromDom = () => {
    const qTexts = document.querySelectorAll("[data-q-text]");
    if (!qTexts.length) return;
    state.draftQuestions = Array.from(qTexts).map((el, idx) => ({
      question: el.value,
      options: [0, 1, 2, 3].map((oi) => document.querySelector(`[data-q-opt="${idx}-${oi}"]`)?.value || ""),
      correctIndex: Number(document.querySelector(`[data-q-correct="${idx}"]`)?.value || 0),
    }));
  };
  document.getElementById("rpAddQuestionBtn")?.addEventListener("click", () => {
    syncDraftFromDom();
    state.draftQuestions.push({ question: "", options: ["", "", "", ""], correctIndex: 0 });
    render();
  });
  document.querySelectorAll("[data-remove-q]").forEach((btn) => {
    btn.addEventListener("click", () => {
      syncDraftFromDom();
      state.draftQuestions.splice(Number(btn.dataset.removeQ), 1);
      render();
    });
  });
  document.getElementById("rpQuizForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    syncDraftFromDom();
    const fd = new FormData(e.currentTarget);
    const universal = fd.get("universal") === "on";
    const targetBatchId = String(fd.get("targetBatchId") || "");
    const course = state.courses.find((c) => c.id === targetBatchId);
    if (!universal && !targetBatchId) {
      toast("Select a target batch or mark Universal.");
      return;
    }
    const questions = state.draftQuestions
      .map((q) => ({
        question: q.question.trim(),
        options: q.options.map((o) => o.trim()).filter(Boolean),
        correctOptionIndex: Number(q.correctIndex || 0),
      }))
      .filter((q) => q.question && q.options.length >= 2);
    if (!questions.length) {
      toast("Add at least 1 valid question with 2+ options.");
      return;
    }
    try {
      const qId = safeId(`quiz_${Date.now()}`);
      await setDoc(doc(db, "customQuizzes", qId), {
        title: String(fd.get("title") || "").trim().slice(0, 120),
        subject: String(fd.get("subject") || "General").trim().slice(0, 60),
        examGoalName: String(fd.get("examGoalName") || "IIT_JEE"),
        durationMinutes: Math.max(2, Math.min(180, Number(fd.get("durationMinutes") || 30))),
        marksPerCorrect: Math.max(1, Math.min(10, Number(fd.get("marksPerCorrect") || 4))),
        negativeMark: Math.max(0, Math.min(5, Number(fd.get("negativeMark") || 0))),
        difficulty: String(fd.get("difficulty") || "Moderate"),
        createdByRole: state.roleLabel.slice(0, 80),
        universal,
        targetBatchId: universal ? "" : targetBatchId,
        targetBatchTitle: universal ? "All Students" : (course?.title || targetBatchId),
        questionsJson: JSON.stringify(questions),
        createdByUid: state.user.uid,
        createdByEmail: String(state.user.email || "").toLowerCase(),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      state.draftQuestions = [{ question: "", options: ["", "", "", ""], correctIndex: 0 }];
      toast("Test / DPP published live!");
      render();
    } catch (err) {
      toast(err?.message || "Could not publish test.");
    }
  });
  document.querySelectorAll("[data-delete-quiz]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      if (!confirm("Delete this Test / DPP?")) return;
      try {
        await deleteDoc(doc(db, "customQuizzes", btn.dataset.deleteQuiz));
        toast("Test deleted.");
      } catch (err) {
        toast(err?.message || "Could not delete test.");
      }
    });
  });

  // Coupons
  document.getElementById("rpCouponForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.currentTarget);
    const code = String(fd.get("code") || "").trim().toUpperCase().replace(/[^A-Z0-9_\-]/g, "").slice(0, 24);
    const discountType = String(fd.get("discountType") || "PERCENT");
    const discountValue = Math.max(1, Number(fd.get("discountValue") || 1));
    const targetBatchId = String(fd.get("targetBatchId") || "ALL");
    const course = state.courses.find((c) => c.id === targetBatchId);
    if (code.length < 2) {
      toast("Coupon code must be at least 2 characters.");
      return;
    }
    try {
      await setDoc(doc(db, "coupons", safeId(`cp_${code}`)), {
        code,
        discountType,
        discountValue: discountType === "PERCENT" ? Math.min(100, discountValue) : Math.min(100000, discountValue),
        targetBatchId,
        targetBatchTitle: targetBatchId === "ALL" ? "All Batches" : (course?.title || targetBatchId),
        active: true,
        createdByUid: state.user.uid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      toast("Coupon created!");
      e.currentTarget.reset();
    } catch (err) {
      toast(err?.message || "Could not create coupon.");
    }
  });
  document.querySelectorAll("[data-toggle-coupon]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await updateDoc(doc(db, "coupons", btn.dataset.toggleCoupon), {
          active: btn.dataset.active !== "1",
          updatedAt: serverTimestamp(),
        });
      } catch (err) {
        toast(err?.message || "Could not toggle coupon.");
      }
    });
  });
  document.querySelectorAll("[data-delete-coupon]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await deleteDoc(doc(db, "coupons", btn.dataset.deleteCoupon));
        toast("Coupon deleted.");
      } catch (err) {
        toast(err?.message || "Could not delete coupon.");
      }
    });
  });

  // Helpline & Gateway settings
  document.getElementById("rpHelplineForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.currentTarget);
    const ref = doc(db, "appConfig", "helpline");
    const snap = await getDoc(ref);
    const payload = {
      phoneNumber: String(fd.get("phoneNumber") || "").trim().slice(0, 24),
      supportHours: String(fd.get("supportHours") || "").trim().slice(0, 80),
      supportNote: String(fd.get("supportNote") || "").trim().slice(0, 160),
      updatedByUid: state.user.uid,
      updatedByEmail: String(state.user.email || "").toLowerCase(),
      updatedAt: serverTimestamp(),
    };
    try {
      if (snap.exists()) await updateDoc(ref, payload);
      else await setDoc(ref, { ...payload, createdAt: serverTimestamp() });
      toast("Helpline updated live!");
    } catch (err) {
      toast(err?.message || "Could not save helpline.");
    }
  });

  document.getElementById("rpGatewayForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.currentTarget);
    const publicKeyId = String(fd.get("publicKeyId") || "").trim().slice(0, 80);
    const backendBaseUrl = String(fd.get("backendBaseUrl") || "").trim().slice(0, 240);
    if (publicKeyId.length < 6 || /secret/i.test(publicKeyId)) {
      toast("Enter a valid Razorpay PUBLIC Key ID (never a secret key).");
      return;
    }
    if (backendBaseUrl && !/^https:\/\//i.test(backendBaseUrl)) {
      toast("Backend URL must start with https://");
      return;
    }
    const ref = doc(db, "appConfig", "gateway");
    const snap = await getDoc(ref);
    const payload = {
      publicKeyId,
      backendBaseUrl,
      serverSecretNote: String(fd.get("serverSecretNote") || "").trim().slice(0, 160),
      updatedByUid: state.user.uid,
      updatedByEmail: String(state.user.email || "").toLowerCase(),
      updatedAt: serverTimestamp(),
    };
    try {
      if (snap.exists()) await updateDoc(ref, payload);
      else await setDoc(ref, { ...payload, createdAt: serverTimestamp() });
      toast("Payment Gateway updated!");
    } catch (err) {
      toast(err?.message || "Could not save gateway config.");
    }
  });

  // Notifications
  document.getElementById("rpNotifForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.currentTarget);
    const batchId = String(fd.get("batchId") || "");
    const course = state.courses.find((c) => c.id === batchId);
    if (!batchId) {
      toast("Select a batch first.");
      return;
    }
    try {
      await setDoc(doc(db, "batchNotifications", safeId(`ntf_${Date.now()}`)), {
        batchId,
        batchTitle: String(course?.title || batchId).slice(0, 120),
        title: String(fd.get("title") || "").trim().slice(0, 120),
        message: String(fd.get("message") || "").trim().slice(0, 1000),
        category: String(fd.get("category") || "ANNOUNCEMENT"),
        senderUid: state.user.uid,
        senderName: String(state.profile?.displayName || state.user.displayName || "Admin").slice(0, 80),
        senderEmail: String(state.user.email || "").toLowerCase(),
        senderRole: e.currentTarget.dataset.senderRole === "Master Admin" ? "Master Admin" : "Batch Manager",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      toast("Notification sent to batch!");
      e.currentTarget.reset();
    } catch (err) {
      toast(err?.message || "Could not send notification.");
    }
  });
  document.querySelectorAll("[data-delete-notif]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await deleteDoc(doc(db, "batchNotifications", btn.dataset.deleteNotif));
        toast("Notification deleted.");
      } catch (err) {
        toast(err?.message || "Could not delete.");
      }
    });
  });

  // Teacher Studio: Live classes, notes, polls
  document.getElementById("rpLiveForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.currentTarget);
    const videoUrl = String(fd.get("videoUrl") || "").trim();
    if (/youtube\.com|youtu\.be/i.test(videoUrl)) {
      toast("YouTube links are blocked! Use a Zoom link or direct HTTPS video/MP3 URL.");
      return;
    }
    const batchId = String(fd.get("batchId") || "");
    const course = state.courses.find((c) => c.id === batchId);
    const nowMs = Date.now();
    const payload = {
      batchId,
      batchTitle: String(course?.title || batchId).slice(0, 120),
      teacherId: state.user.uid,
      teacherName: String(state.profile?.displayName || state.user.displayName || "Teacher").slice(0, 80),
      teacherEmail: String(state.user.email || "").toLowerCase(),
      title: String(fd.get("title") || "").trim().slice(0, 140),
      subject: String(fd.get("subject") || "General").trim().slice(0, 60),
      boardNote: String(fd.get("boardNote") || "").trim().slice(0, 1500),
      boardFormula: String(fd.get("boardFormula") || "").trim().slice(0, 300),
      status: String(fd.get("status") || "LIVE"),
      recordingEnabled: true,
      recordingPublished: String(fd.get("status")) === "ENDED",
      startedAtMillis: nowMs,
      endedAtMillis: String(fd.get("status")) === "ENDED" ? nowMs : 0,
      updatedByUid: state.user.uid,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    };
    if (videoUrl) payload.videoUrl = videoUrl.slice(0, 1000);
    try {
      const sid = safeId(`live_${nowMs}`);
      await setDoc(doc(db, "liveSessions", sid), payload);
      toast("Live class published!");
      e.currentTarget.reset();
    } catch (err) {
      toast(err?.message || "Could not start live class.");
    }
  });
  document.querySelectorAll("[data-toggle-session-status]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const isLive = btn.dataset.status === "LIVE";
      try {
        await updateDoc(doc(db, "liveSessions", btn.dataset.toggleSessionStatus), {
          status: isLive ? "ENDED" : "LIVE",
          recordingPublished: isLive,
          endedAtMillis: isLive ? Date.now() : 0,
          updatedByUid: state.user.uid,
          updatedAt: serverTimestamp(),
        });
        toast(isLive ? "Live class ended." : "Live class reopened.");
      } catch (err) {
        toast(err?.message || "Could not update status.");
      }
    });
  });
  document.querySelectorAll("[data-delete-session]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      if (!confirm("Delete this class session?")) return;
      try {
        await deleteDoc(doc(db, "liveSessions", btn.dataset.deleteSession));
        toast("Class deleted.");
      } catch (err) {
        toast(err?.message || "Could not delete class.");
      }
    });
  });

  document.getElementById("rpClassNoteForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.currentTarget);
    const sid = String(fd.get("sessionId") || "");
    const session = state.liveSessions.find((s) => s.id === sid);
    if (!session) return;
    try {
      await setDoc(doc(db, "liveClassNotes", safeId(`cnote_${Date.now()}`)), {
        sessionId: session.id,
        batchId: session.batchId,
        batchTitle: String(session.batchTitle || "Batch").slice(0, 120),
        sessionTitle: String(session.title || "Class").slice(0, 140),
        subject: String(session.subject || "General").slice(0, 60),
        noteTitle: String(fd.get("noteTitle") || "").trim().slice(0, 140),
        noteContent: String(fd.get("noteContent") || "").trim().slice(0, 4000),
        keyTakeaways: String(fd.get("keyTakeaways") || "").trim().slice(0, 1500),
        teacherId: state.user.uid,
        teacherName: String(state.profile?.displayName || state.user.displayName || "Teacher").slice(0, 80),
        teacherEmail: String(state.user.email || "").toLowerCase(),
        createdByUid: state.user.uid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      toast("Class note published!");
      e.currentTarget.reset();
    } catch (err) {
      toast(err?.message || "Could not publish class note.");
    }
  });
  document.querySelectorAll("[data-delete-class-note]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await deleteDoc(doc(db, "liveClassNotes", btn.dataset.deleteClassNote));
        toast("Class note deleted.");
      } catch (err) {
        toast(err?.message || "Could not delete note.");
      }
    });
  });

  document.getElementById("rpPollForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.currentTarget);
    const sid = String(fd.get("sessionId") || "");
    const session = state.liveSessions.find((s) => s.id === sid);
    if (!session) return;
    const options = [fd.get("opt0"), fd.get("opt1"), fd.get("opt2"), fd.get("opt3")]
      .map((x) => String(x || "").trim().slice(0, 100))
      .filter(Boolean);
    if (options.length < 2) {
      toast("Provide at least 2 poll options.");
      return;
    }
    try {
      await setDoc(doc(db, "livePolls", safeId(`poll_${Date.now()}`)), {
        sessionId: session.id,
        batchId: session.batchId,
        batchTitle: String(session.batchTitle || "Batch").slice(0, 120),
        question: String(fd.get("question") || "").trim().slice(0, 240),
        options,
        correctOptionIndex: -1,
        active: true,
        createdByUid: state.user.uid,
        createdByEmail: String(state.user.email || "").toLowerCase(),
        createdByName: String(state.profile?.displayName || state.user.displayName || "Teacher").slice(0, 80),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      toast("Live poll launched!");
      e.currentTarget.reset();
    } catch (err) {
      toast(err?.message || "Could not launch poll.");
    }
  });
  document.querySelectorAll("[data-toggle-poll]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await updateDoc(doc(db, "livePolls", btn.dataset.togglePoll), {
          active: btn.dataset.active !== "1",
          updatedAt: serverTimestamp(),
        });
      } catch (err) {
        toast(err?.message || "Could not update poll.");
      }
    });
  });
  document.querySelectorAll("[data-delete-poll]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await deleteDoc(doc(db, "livePolls", btn.dataset.deletePoll));
        toast("Poll deleted.");
      } catch (err) {
        toast(err?.message || "Could not delete poll.");
      }
    });
  });
}
