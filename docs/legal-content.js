export const FIRESTORE_DATABASE_ID = "ai-studio-android-vidyawal-cacf426d-2663-4d6f-888e-6a5045e8a1b3";

export const FIREBASE_CONFIG = {
  apiKey: "AIzaSyDiG90NxbpdssUja01f1l030Zl6aqhOmoQ",
  authDomain: "gen-lang-client-0994160272.firebaseapp.com",
  projectId: "gen-lang-client-0994160272",
  storageBucket: "gen-lang-client-0994160272.firebasestorage.app",
  messagingSenderId: "504646933246",
  appId: "1:504646933246:android:597051a975a301afa8e3af",
};

export const COPYRIGHT_LINE =
  "Copyright \u00A9 2026 Kolistefre Industries Pvt Ltd. Owned by Kolistefre Industries Private Limited.";

export const DEFAULT_PRIVACY_POLICY = {
  title: "Privacy Policy",
  effectiveDate: "December 18, 2026",
  content: `Kolistefre AI School is owned and operated by Kolistefre Industries Private Limited (Copyright © 2026 Kolistefre Industries Pvt Ltd).

## 1. Information We Collect
- Google Account Information: Name, email address, and Firebase User ID obtained through Google Sign-In for authentication and role access.
- Profile & Contact Details (Optional): Phone number and address entered voluntarily by the student inside their profile.
- Academic & Learning Activity: Enrolled batches, assigned Roll Numbers, lecture watch progress, study notes, quiz/test attempts, live class chat messages, live poll responses, and customer support tickets.
- Payment Records: Batch purchase order/payment reference IDs processed securely via Razorpay. We do not store card numbers, UPI PINs, or bank passwords on our servers.

## 2. How We Use Information
- To authenticate users securely and provide access to enrolled batches, live classes, tests, and study notes.
- To assign unique batch Roll Numbers and allow authorized batch teachers/managers to manage classes and support requests.
- To process course enrollments and verify payments.
- To send optional batch and class notifications when enabled by the user.

## 3. App Permissions
- INTERNET: Required to sign in, sync courses, attend live classes, and process payments.
- POST_NOTIFICATIONS (Optional): Used only to alert enrolled students about batch updates and live classes.

## 4. Third-Party Services
- Google Firebase (Authentication & Cloud Firestore): Used for secure Google Sign-In and cloud data storage with encrypted transit (HTTPS/TLS).
- Razorpay: Used to process paid batch checkouts securely.

## 5. Account & Data Deletion
Users can permanently delete their account and associated learning data anytime inside the app via Profile -> Delete Account & Data, by submitting a request at https://kolistefre.online/delete-account.html, or by emailing kolistefre54@gmail.com.

## 6. Ownership & Contact Us
Kolistefre AI School is owned by Kolistefre Industries Private Limited. For privacy questions or support, email kolistefre54@gmail.com.`,
};

export const DEFAULT_TERMS_AND_CONDITIONS = {
  title: "Terms & Conditions",
  effectiveDate: "December 30, 2026",
  content: `Welcome to Kolistefre AI School, owned and operated by Kolistefre Industries Private Limited (Copyright © 2026 Kolistefre Industries Pvt Ltd). By using our Android app or website (https://kolistefre.online), you agree to these Terms & Conditions.

## 1. Account & Access
- You must sign in using a valid Google account and provide accurate profile information.
- You are responsible for keeping your account secure and for all activity conducted under your account.
- Admins and Batch Managers may restrict or remove access for spam, misuse, harassment, or policy violations.

## 2. Courses, Live Classes & Content
- All batches, live Zoom sessions, recorded video/audio lectures, tests, DPPs, and study notes are strictly for personal educational use.
- Recording, redistributing, reselling, or sharing paid course content without written permission from Kolistefre Industries Private Limited is prohibited.

## 3. Payments & Enrollments
- Free batches can be enrolled directly inside the app or desktop web portal.
- Paid batch enrollments are processed securely through Razorpay inside the Android app.
- Any fee disputes or billing questions can be raised via Support Tickets or by emailing kolistefre54@gmail.com.

## 4. Community Guidelines & Feedback
- Users must keep live class chat, polls, support requests, and public feedback respectful, lawful, and free of hate speech or spam.
- Public feedback is visible to all visitors. Master Admin reserves the right to review and delete inappropriate feedback entries.

## 5. Intellectual Property & Ownership
- Copyright © 2026 Kolistefre Industries Pvt Ltd. All rights, trademarks, branding, software, and educational materials are owned by Kolistefre Industries Private Limited.

## 6. Changes to Terms
- Kolistefre Industries Private Limited may update these Terms & Conditions from time to time. Updated terms take effect immediately upon publishing on this page.

## 7. Contact
For legal, billing, or support inquiries, email kolistefre54@gmail.com.`,
};

export function escHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}

// Safely renders plain text (supports "## Heading" and "- bullet" lines) with zero raw HTML injection
export function renderPlainLegalContent(rawText) {
  const lines = String(rawText ?? "").replaceAll("\r\n", "\n").split("\n");
  const out = [];
  let inList = false;

  const closeList = () => {
    if (inList) {
      out.push("</ul>");
      inList = false;
    }
  };

  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line) {
      closeList();
      continue;
    }
    if (line.startsWith("## ")) {
      closeList();
      out.push(`<h2>${escHtml(line.slice(3).trim())}</h2>`);
    } else if (line.startsWith("# ")) {
      closeList();
      out.push(`<h2>${escHtml(line.slice(2).trim())}</h2>`);
    } else if (line.startsWith("- ") || line.startsWith("* ")) {
      if (!inList) {
        out.push("<ul>");
        inList = true;
      }
      out.push(`<li>${escHtml(line.slice(2).trim())}</li>`);
    } else {
      closeList();
      out.push(`<p>${escHtml(line)}</p>`);
    }
  }
  closeList();
  return out.join("\n");
}
