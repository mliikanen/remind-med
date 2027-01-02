package com.mikonoma.remindmed.sync

class FakeCloudTest : CloudTest() {
    override val user = "anna"
    override val cloud = FakeCloud(FakeAccounts())
}
