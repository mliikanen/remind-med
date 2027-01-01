package com.mikonoma.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API

class Checks : IssueRegistry() {
    override val issues = listOf(ClockReadDetector.ISSUE)
    override val api = CURRENT_API
    override val vendor = Vendor(vendorName = "Remind Med")
}
