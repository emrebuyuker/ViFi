package com.salticusteam.vifi.core.model

// Added in 2.5 — the Firebase Analytics wire format of each event, kept free of Firebase types so it is unit-testable.
/** Event name as sent to Analytics. The names are the contract shared with iOS; never rename one. */
val AnalyticsEvent.firebaseName: String
    get() = when (this) {
        is AnalyticsEvent.ScreenView -> AnalyticsNames.SCREEN_VIEW
        is AnalyticsEvent.Browse -> "browse_level"
        is AnalyticsEvent.ExamOpened -> "exam_open"
        AnalyticsEvent.RecentExamOpened -> "recent_exam_open"
        // The file viewer's and the question screen's opens are one event (iOS), told apart by `kind`.
        is AnalyticsEvent.StructuredExamOpened -> "exam_open"
        is AnalyticsEvent.AnswerRevealed -> "answer_revealed"
        is AnalyticsEvent.ExamUnlockSheetShown -> "unlock_sheet_shown"
        AnalyticsEvent.EarnCoinsTapped -> "earn_coins_tapped"
        is AnalyticsEvent.ExamUnlocked -> "exam_unlock"
        is AnalyticsEvent.ExamUnlockFailed -> "exam_unlock_failed"
        is AnalyticsEvent.ExamSubmitted -> "exam_submit"
        is AnalyticsEvent.ExamSubmitFailed -> "exam_submit_failed"
        is AnalyticsEvent.LoginCodeRequested -> "login_code_requested"
        AnalyticsEvent.LoginSucceeded -> "login_success"
        is AnalyticsEvent.LoginFailed -> "login_failed"
        is AnalyticsEvent.OnboardingCompleted -> "onboarding_complete"
        AnalyticsEvent.ProfileCompleted -> "profile_completed"
        AnalyticsEvent.ProfileUpdated -> "profile_updated"
        is AnalyticsEvent.SearchUsed -> "search_used"
        AnalyticsEvent.SignedOut -> "sign_out"
        AnalyticsEvent.AccountDeleted -> "account_deleted"
        is AnalyticsEvent.UpdatePromptShown -> "update_prompt_shown"
        is AnalyticsEvent.UpdateAction -> "update_action"
        is AnalyticsEvent.SubmissionApproved -> "submission_approved"
        AnalyticsEvent.SubmissionRejected -> "submission_rejected"
        is AnalyticsEvent.NotificationPrimingShown -> "notification_priming_shown"
        is AnalyticsEvent.NotificationPrimingAccepted -> "notification_priming_accepted"
        is AnalyticsEvent.NotificationPrimingDeclined -> "notification_priming_declined"
        is AnalyticsEvent.MarketingConsentShown -> "marketing_consent_shown"
        is AnalyticsEvent.MarketingConsentAccepted -> "marketing_consent_accepted"
        is AnalyticsEvent.MarketingConsentDeclined -> "marketing_consent_declined"
        is AnalyticsEvent.PracticeStarted -> "practice_started"
        AnalyticsEvent.PracticeAnswerRevealed -> "practice_answer_revealed"
        AnalyticsEvent.PracticeLimitReached -> "practice_limit_reached"
        AnalyticsEvent.PracticePaywallOpened -> "practice_paywall_opened"
    }

/** Parameters as sent to Analytics (values are `String`, `Long` or `Boolean`), or `null` when the event has none. */
val AnalyticsEvent.firebaseParameters: Map<String, Any>?
    get() = when (this) {
        is AnalyticsEvent.ScreenView -> mapOf(AnalyticsNames.SCREEN_NAME to name)
        is AnalyticsEvent.Browse -> mapOf("level" to level.analyticsName)
        is AnalyticsEvent.ExamOpened -> mapOf("kind" to kind.raw)
        is AnalyticsEvent.StructuredExamOpened -> mapOf(
            "kind" to AnalyticsValues.EXAM_KIND_STRUCTURED,
            "question_count" to questionCount.toLong(),
        )
        is AnalyticsEvent.AnswerRevealed -> mapOf("question_order" to questionOrder.toLong())
        is AnalyticsEvent.ExamUnlockSheetShown -> mapOf("can_afford" to canAfford)
        is AnalyticsEvent.ExamUnlocked -> mapOf(
            "exam_kind" to kind.raw,
            "coins_spent" to coinsSpent.toLong(),
            "already_unlocked" to alreadyUnlocked,
        )
        is AnalyticsEvent.ExamSubmitted -> buildMap {
            put("exam_kind", kind.raw)
            put("file_count", fileCount.toLong())
            tier?.let { put("estimated_tier", it.raw) }
        }
        is AnalyticsEvent.LoginCodeRequested -> mapOf("resend" to isResend)
        is AnalyticsEvent.OnboardingCompleted -> mapOf("method" to method, "source" to source)
        is AnalyticsEvent.SearchUsed -> mapOf("level" to level.analyticsName, "zero_results" to zeroResults)
        is AnalyticsEvent.UpdatePromptShown -> mapOf("type" to if (isRequired) "required" else "optional")
        is AnalyticsEvent.UpdateAction -> mapOf("action" to action)
        is AnalyticsEvent.SubmissionApproved -> mapOf("tier" to tier.raw)
        is AnalyticsEvent.LoginFailed -> mapOf("reason" to reason, "step" to step)
        is AnalyticsEvent.ExamUnlockFailed -> mapOf("reason" to reason)
        is AnalyticsEvent.ExamSubmitFailed -> mapOf("reason" to reason)
        is AnalyticsEvent.NotificationPrimingShown -> mapOf("source" to source.raw)
        is AnalyticsEvent.NotificationPrimingAccepted -> mapOf("source" to source.raw)
        is AnalyticsEvent.NotificationPrimingDeclined -> mapOf("source" to source.raw)
        is AnalyticsEvent.MarketingConsentShown -> mapOf("source" to source.raw)
        is AnalyticsEvent.MarketingConsentAccepted -> mapOf("source" to source.raw)
        is AnalyticsEvent.MarketingConsentDeclined -> mapOf("source" to source.raw)
        is AnalyticsEvent.PracticeStarted -> mapOf("exam_type" to examType.raw, "scope" to scope.raw)
        AnalyticsEvent.RecentExamOpened,
        AnalyticsEvent.EarnCoinsTapped,
        AnalyticsEvent.LoginSucceeded,
        AnalyticsEvent.ProfileCompleted,
        AnalyticsEvent.ProfileUpdated,
        AnalyticsEvent.SignedOut,
        AnalyticsEvent.AccountDeleted,
        AnalyticsEvent.SubmissionRejected,
        AnalyticsEvent.PracticeAnswerRevealed,
        AnalyticsEvent.PracticeLimitReached,
        AnalyticsEvent.PracticePaywallOpened,
        -> null
    }

/** Stable, language-independent level names for reports. */
val ArchiveLevel.analyticsName: String
    get() = when (this) {
        ArchiveLevel.UNIVERSITY -> "university"
        ArchiveLevel.FACULTY -> "faculty"
        ArchiveLevel.DEPARTMENT -> "department"
        ArchiveLevel.LESSON -> "lesson"
        ArchiveLevel.EXAM -> "exam"
    }

/** Firebase's own reserved names (`FirebaseAnalytics.Event.SCREEN_VIEW` / `Param.SCREEN_NAME`). */
object AnalyticsNames {
    const val SCREEN_VIEW = "screen_view"
    const val SCREEN_NAME = "screen_name"
}

// Added in 2.5 — the screen names reported by screen_view (iOS parity; Analytics' automatic reporting is off).
object AnalyticsScreen {
    const val HOME = "Home"
    const val BROWSE = "Browse"
    const val LOGIN = "Login"
    const val ONBOARDING = "Onboarding"
    const val PROFILE_COMPLETION = "ProfileCompletion"
    const val EDIT_PROFILE = "EditProfile"
    const val ADD_EXAM = "AddExam"
    const val EXAM_VIEWER = "ExamViewer"
    const val EXAM_PDF = "ExamPDF"
    const val EXAM_IMAGES = "ExamImages"
    const val INBOX = "Inbox"
    const val MODERATION = "Moderation"
    const val ABOUT = "About"
    const val ACCOUNT = "Account"

    // Added in 4.0.0 — the ViFi Premium paywall (iOS `screenView(name: "Paywall")`).
    const val PAYWALL = "Paywall"

    // Added in 4.1.0 — Account › Bildirim Ayarları (iOS `screenView(name: "NotificationSettings")`).
    const val NOTIFICATION_SETTINGS = "NotificationSettings"

    // Added in 4.1.0 — the admin "Bildirim Gönder" composer (iOS `screenView(name: "NotificationComposer")`).
    const val NOTIFICATION_COMPOSER = "NotificationComposer"

    // Added in 4.1.0 — the admin notification history (iOS `screenView(name: "NotificationHistory")`).
    const val NOTIFICATION_HISTORY = "NotificationHistory"

    // Added in 4.2.0 — the "Sınava gir" setup (iOS `screenView(name: "PracticeSetup")`).
    const val PRACTICE_SETUP = "PracticeSetup"

    // Added in 4.2.0 — the "Sınava gir" session (iOS `screenView(name: "PracticeSession")`).
    const val PRACTICE_SESSION = "PracticeSession"

    // Added in 4.2.0 — the structured exam's question screen (iOS `screenView(name: "StructuredExam")`).
    const val STRUCTURED_EXAM = "StructuredExam"

    // Added in 4.3.0 — a question figure opened full screen (iOS `screenView(name: "QuestionFigure")`).
    const val QUESTION_FIGURE = "QuestionFigure"
}

// Added in 2.5 — fixed values of event parameters that iOS reports as plain strings.
object AnalyticsValues {
    /** `onboarding_complete.method`. */
    const val ONBOARDING_FINISHED = "finished"
    const val ONBOARDING_SKIPPED = "skipped"

    /** `onboarding_complete.source`. */
    const val ONBOARDING_SOURCE_FIRST_LAUNCH = "first_launch"

    // Added in 2.5 — the tour replayed from About; it never marks the tour as seen.
    const val ONBOARDING_SOURCE_REPLAY = "replay"

    /** `update_action.action`. */
    const val UPDATE_ACTION_UPDATE = "update"
    const val UPDATE_ACTION_SKIP = "skip"
    const val UPDATE_ACTION_LATER = "later"

    // Added in 4.2.0 — `exam_open.kind` of an exam opened on the question screen (file exams send `JPG` / `PDF`).
    const val EXAM_KIND_STRUCTURED = "structured"
}
