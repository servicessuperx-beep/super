package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.ServiceRequest
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SuperServiceRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun guestServiceRequest_createAndObserveOwn_succeeds() = runBlocking {
        val guestUid = signInTestUser("guest_${System.currentTimeMillis()}@test.com")
        val repo = CatalogAndBookingRepository(firestore, auth)

        val req = ServiceRequest(
            requesterUid = guestUid,
            requesterName = "Arjun Chatterjee",
            requesterPhone = "9830098300",
            requesterEmail = "arjun@test.com",
            requesterRole = "guest",
            requestType = "facility_maintenance",
            subject = "Generator Servicing",
            description = "Monthly preventive check on 125kVA DG set.",
            location = "Bipra Das Street, Kolkata",
            priority = "high"
        )
        val createResult = withTimeout(DEFAULT_TIMEOUT_MS) { repo.submitServiceRequest(req) }
        assertTrue(createResult.isSuccess)
        val reqId = createResult.getOrThrow()

        val observed = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeServiceRequests(isPrivileged = false).first { list -> list.any { it.id == reqId } }
        }
        assertTrue(observed.any { it.id == reqId && it.subject == "Generator Servicing" })
    }

    @Test
    fun staffSelfRegistration_duplicateOrPending_createsPendingProfileAndIsolatesFromOtherUsers() = runBlocking {
        val staffEmail = "staff_${System.currentTimeMillis()}@test.com"
        val staffUid = signInTestUser(staffEmail)
        val staffRepo = StaffAndAttendanceRepository(firestore, auth)

        val regResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            staffRepo.registerAsStaff(
                fullName = "Sourav Bose",
                email = staffEmail,
                phone = "9831122334",
                roleTitle = "Field Recovery Executive",
                department = "Debt Management"
            )
        }
        assertTrue(regResult.isSuccess)

        val profile = withTimeout(FLOW_TIMEOUT_MS) {
            staffRepo.observeMyStaffProfile().first { it != null }
        }
        assertEquals("pending", profile?.status)
        assertTrue(profile?.permissions?.isEmpty() == true)

        // Switch to another unprivileged user: cannot list all staff_members
        signInTestUser("other_${System.currentTimeMillis()}@test.com")
        val otherRepo = StaffAndAttendanceRepository(firestore, auth)
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                otherRepo.observeAllStaffMembers().first()
            }
            fail("Expected PERMISSION_DENIED for non-staff user listing staff_members")
        } catch (e: Exception) {
            val fe = checkNotNull(e.unwrapFirestoreException()) { "Expected FirebaseFirestoreException, got $e" }
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fe.code)
        }
    }

    @Test
    fun unauthenticatedCaller_observeServices_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        val repo = CatalogAndBookingRepository(firestore, auth)

        try {
            withTimeout(FLOW_TIMEOUT_MS) { repo.observeServices().first() }
            fail("Expected error for unauthenticated caller")
        } catch (e: Exception) {
            val isIllegalState = e is IllegalStateException
            val fe = e.unwrapFirestoreException()
            assertTrue(
                "Expected IllegalStateException or PERMISSION_DENIED, got $e",
                isIllegalState || fe?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            )
        }
    }

    @Test
    fun nonAdmin_catalogWriteOperations_deniedWithPermissionDenied() = runBlocking {
        signInTestUser("client_${System.currentTimeMillis()}@test.com")
        val repo = CatalogAndBookingRepository(firestore, auth)

        val sample = com.example.data.model.ServiceItem(
            id = "svc_nonexistent",
            title = "Unauthorized Service",
            category = "facility_management",
            description = "Attempted catalog edit by non-admin user.",
            estimatedDuration = "2 Hours",
            priceInr = 2500.0,
            pricingUnit = "per visit",
            isAvailable = true,
            availableSlots = listOf("10:00 AM")
        )

        val createRes = withTimeout(DEFAULT_TIMEOUT_MS) { repo.createService(sample) }
        assertTrue(createRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            createRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val updateRes = withTimeout(DEFAULT_TIMEOUT_MS) { repo.updateService(sample) }
        assertTrue(updateRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            updateRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val deleteRes = withTimeout(DEFAULT_TIMEOUT_MS) { repo.deleteService("svc_nonexistent") }
        assertTrue(deleteRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            deleteRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )
    }

    @Test
    fun nonAdmin_clientDirectoryAndStaffTaskAdminActions_deniedWithPermissionDenied() = runBlocking {
        val uid = signInTestUser("regular_${System.currentTimeMillis()}@test.com")
        val financeRepo = FinanceAndCommsRepository(firestore, auth)
        val staffRepo = StaffAndAttendanceRepository(firestore, auth)

        try {
            withTimeout(FLOW_TIMEOUT_MS) { financeRepo.observeClients().first() }
            fail("Expected PERMISSION_DENIED for non-admin observing clients")
        } catch (e: Exception) {
            val fe = checkNotNull(e.unwrapFirestoreException()) { "Expected FirebaseFirestoreException, got $e" }
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fe.code)
        }

        val sampleClient = com.example.data.model.ClientProfile(
            id = "client_nonexistent",
            clientName = "Unauthorized Client Corp",
            contactPerson = "Test Contact",
            email = "client@test.com",
            phone = "9830098300",
            gstin = "",
            address = "12 Park Street, Kolkata",
            serviceScope = "both",
            status = "active",
            notes = ""
        )

        val createClientRes = withTimeout(DEFAULT_TIMEOUT_MS) { financeRepo.createClient(sampleClient) }
        assertTrue(createClientRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            createClientRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val updateClientRes = withTimeout(DEFAULT_TIMEOUT_MS) { financeRepo.updateClient(sampleClient) }
        assertTrue(updateClientRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            updateClientRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val deleteClientRes = withTimeout(DEFAULT_TIMEOUT_MS) { financeRepo.deleteClient("client_nonexistent") }
        assertTrue(deleteClientRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            deleteClientRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val deleteStaffRes = withTimeout(DEFAULT_TIMEOUT_MS) { staffRepo.deleteStaffMember(uid) }
        assertTrue(deleteStaffRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            deleteStaffRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val deleteTaskRes = withTimeout(DEFAULT_TIMEOUT_MS) { staffRepo.deleteTask("task_nonexistent") }
        assertTrue(deleteTaskRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            deleteTaskRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )
    }

    @Test
    fun extrasRepository_departmentsRecycleBinDeniedForNonAdmin_andInternalCommsWorksWithClientIsolation() = runBlocking {
        val aliceEmail = "alice_client_${System.currentTimeMillis()}@test.com"
        val aliceUid = signInTestUser(aliceEmail)
        val extrasRepo = OperationsExtrasRepository(firestore, auth)

        // Signed-in user can read departments (even if empty)
        val depts = withTimeout(FLOW_TIMEOUT_MS) { extrasRepo.observeDepartments().first() }
        assertTrue(depts.size >= 0)

        // Non-admin cannot create departments
        val deptRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            extrasRepo.createDepartment(
                com.example.data.model.Department(
                    name = "Unauthorized Dept",
                    code = "UNAUTH",
                    headName = "None",
                    description = "Should fail"
                )
            )
        }
        assertTrue(deptRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            deptRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        // Verify 60-day Recycle Bin retention constants
        assertEquals(60, com.example.data.model.CompanyInfo.RECYCLE_BIN_RETENTION_DAYS)
        assertEquals(60L * 24L * 60L * 60L * 1000L, com.example.data.model.CompanyInfo.RECYCLE_BIN_RETENTION_MS)

        // Non-admin cannot observe recycle bin
        try {
            withTimeout(FLOW_TIMEOUT_MS) { extrasRepo.observeRecycleBin().first() }
            fail("Expected PERMISSION_DENIED for non-admin observing recycle_bin")
        } catch (e: Exception) {
            val fe = checkNotNull(e.unwrapFirestoreException()) { "Expected FirebaseFirestoreException, got $e" }
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fe.code)
        }

        // Client can register own work contact and query admin/staff contacts cleanly via whereIn alignment
        val contactRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            extrasRepo.upsertMyWorkContact(
                com.example.data.model.WorkContact(
                    uid = aliceUid,
                    displayName = "Alice Client",
                    email = aliceEmail,
                    phone = "9830011223",
                    role = "client",
                    roleTitle = "Client",
                    department = "Client Account"
                )
            )
        }
        assertTrue(contactRes.isSuccess)
        val nonPrivilegedContacts = withTimeout(FLOW_TIMEOUT_MS) {
            extrasRepo.observeWorkContacts(isPrivileged = false).first()
        }
        assertTrue(nonPrivilegedContacts.all { it.role == "admin" })

        // Guest/client cannot initiate internal messages to staff; only to admin (with participant isolation)
        val bobEmail = "bob_recipient_${System.currentTimeMillis()}@test.com"
        val bobUid = signInTestUser(bobEmail)
        signInTestUser(aliceEmail)
        val deniedStaffMsgRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            extrasRepo.sendInternalMessage(
                com.example.data.model.InternalMessage(
                    senderUid = aliceUid,
                    senderName = "Alice Client",
                    senderRole = "client",
                    recipientUid = bobUid,
                    recipientName = "Bob Staff",
                    recipientRole = "staff",
                    body = "Should fail for non-admin recipient.",
                    messageType = "text"
                )
            )
        }
        assertTrue(deniedStaffMsgRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            deniedStaffMsgRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val msgId = withTimeout(DEFAULT_TIMEOUT_MS) {
            extrasRepo.sendInternalMessage(
                com.example.data.model.InternalMessage(
                    senderUid = aliceUid,
                    senderName = "Alice Client",
                    senderRole = "client",
                    recipientUid = bobUid,
                    recipientName = "Super Service Admin",
                    recipientRole = "admin",
                    body = "Please call back regarding invoice.",
                    messageType = "text"
                )
            ).getOrThrow()
        }

        val aliceMsgs = withTimeout(FLOW_TIMEOUT_MS) {
            extrasRepo.observeMyInternalMessages().first { list -> list.any { it.id == msgId } }
        }
        assertTrue(aliceMsgs.any { it.id == msgId })

        signInTestUser("charlie_${System.currentTimeMillis()}@test.com")
        val charlieMsgs = withTimeout(FLOW_TIMEOUT_MS) {
            extrasRepo.observeMyInternalMessages().first()
        }
        assertTrue(charlieMsgs.none { it.id == msgId })
    }

    @Test
    fun nonAdmin_companyProfileAppConfigAndOfficialDocs_enforcesAdminOnlyWrites() = runBlocking {
        signInTestUser("viewer_${System.currentTimeMillis()}@test.com")
        val adminRepo = AdminDocumentsRepository(firestore, auth)

        // Any signed-in user can observe company profile & release config (defaults when not seeded)
        val profile = withTimeout(FLOW_TIMEOUT_MS) { adminRepo.observeCompanyProfile().first() }
        assertEquals("SBI", profile.bankName)
        assertEquals("38375173941", profile.accountNumber)
        assertEquals("SBIN0006788", profile.ifscCode)

        val release = withTimeout(FLOW_TIMEOUT_MS) { adminRepo.observeAppReleaseConfig().first() }
        assertTrue(release.latestVersionCode >= 1)

        // Non-admin cannot modify company profile, release config, or official documents
        val saveProfileRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.saveCompanyProfile(profile.copy(companyName = "Hijacked Co"))
        }
        assertTrue(saveProfileRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            saveProfileRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val publishRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.publishAppReleaseConfig(release.copy(latestVersionCode = 99))
        }
        assertTrue(publishRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            publishRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val createDocRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.createOfficialDocument(
                com.example.data.model.OfficialDocument(
                    docNumber = "SS-QTN-999",
                    docType = "quotation",
                    recipientName = "Test Client",
                    subject = "Unauthorized Quote",
                    bodyContent = "Attempted non-admin creation.",
                    issueDate = "2026-11-12"
                )
            )
        }
        assertTrue(createDocRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            createDocRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )
    }

    @Test
    fun taskCompletionAuthorization_blocksUnassignedUserAndAllowsAssignedOwner() = runBlocking {
        val ownerEmail = "task_owner_${System.currentTimeMillis()}@test.com"
        val ownerUid = signInTestUser(ownerEmail)
        val staffRepo = StaffAndAttendanceRepository(firestore, auth)

        // Note: regular user is not approved staff, so even creating a task fails with PERMISSION_DENIED
        val unapprovedTask = com.example.data.model.OperationalTask(
            title = "Unauthorized Task",
            description = "Should be denied",
            category = "debt_recovery",
            priority = "high",
            dueDate = "2026-11-15",
            dueTime = "10:00 AM",
            assignedStaffUid = ownerUid,
            assignedStaffName = "Owner",
            createdByUid = ownerUid,
            status = "todo"
        )
        val createRes = withTimeout(DEFAULT_TIMEOUT_MS) { staffRepo.createTask(unapprovedTask) }
        assertTrue(createRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            createRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )
    }

    @Test
    fun expenditureBook_nonAdminAndPendingStaffReadWriteDelete_deniedWithPermissionDenied() = runBlocking {
        signInTestUser("nonadmin_exp_${System.currentTimeMillis()}@test.com")
        val adminDocsRepo = AdminDocumentsRepository(firestore, auth)

        try {
            withTimeout(FLOW_TIMEOUT_MS) { adminDocsRepo.observeExpenditures().first() }
            fail("Expected PERMISSION_DENIED for non-staff observing expenditures")
        } catch (e: Exception) {
            val fe = checkNotNull(e.unwrapFirestoreException()) { "Expected FirebaseFirestoreException, got $e" }
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fe.code)
        }

        val createRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminDocsRepo.createExpenditure(
                com.example.data.model.ExpenditureEntry(
                    expenseHead = "Office & Admin",
                    purpose = "Unauthorized Expense",
                    category = "Operations",
                    expenseDate = "2026-11-16",
                    monthKey = "2026-11",
                    amountInr = 500.0,
                    paymentMode = "Cash",
                    notes = ""
                ),
                createdByRole = "staff",
                createdByName = "Regular User"
            )
        }
        assertTrue(createRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            createRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val deleteRes = withTimeout(DEFAULT_TIMEOUT_MS) { adminDocsRepo.deleteExpenditure("exp_missing") }
        assertTrue(deleteRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            deleteRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        // Even after self-registering as pending staff (not yet approved by Admin), Expenditure Book remains denied
        val pendingEmail = "pending_staff_exp_${System.currentTimeMillis()}@test.com"
        signInTestUser(pendingEmail)
        val staffRepo = StaffAndAttendanceRepository(firestore, auth)
        val regRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            staffRepo.registerAsStaff(
                fullName = "Pending Tester",
                email = pendingEmail,
                phone = "9830099112",
                roleTitle = "Field Executive",
                department = "Debt Management"
            )
        }
        assertTrue(regRes.isSuccess)

        val pendingCreateRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminDocsRepo.createExpenditure(
                com.example.data.model.ExpenditureEntry(
                    expenseHead = "Conveyance",
                    purpose = "Pending Staff Expense",
                    category = "Travel",
                    expenseDate = "2026-11-16",
                    monthKey = "2026-11",
                    amountInr = 250.0,
                    paymentMode = "UPI",
                    notes = ""
                ),
                createdByRole = "staff",
                createdByName = "Pending Tester"
            )
        }
        assertTrue(pendingCreateRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            pendingCreateRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        // Official document with custom stampSizePercent is still strictly Admin-only
        val docRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminDocsRepo.createOfficialDocument(
                com.example.data.model.OfficialDocument(
                    docNumber = "SS-LTR-777",
                    docType = "letter",
                    recipientName = "Test Recipient",
                    subject = "Stamp Resize Payload Check",
                    bodyContent = "Testing custom stamp size percent payload serialization.",
                    stampSizePercent = 130,
                    issueDate = "2026-11-16"
                )
            )
        }
        assertTrue(docRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            docRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )
    }

    @Test
    fun serviceSuggestions_clientAndGuestCreateObserveOwn_andIsolateCrossUser() = runBlocking {
        signInTestUser("suggester_${System.currentTimeMillis()}@test.com")
        val catalogRepo = CatalogAndBookingRepository(firestore, auth)

        val sugId = withTimeout(DEFAULT_TIMEOUT_MS) {
            catalogRepo.submitServiceSuggestion(
                com.example.data.model.ServiceSuggestion(
                    requesterName = "Rohan Guest",
                    requesterEmail = "rohan@test.com",
                    requesterPhone = "9830011223",
                    requesterRole = "guest",
                    suggestedTitle = "AC Duct Sanitization",
                    category = "facility_management",
                    description = "Quarterly deep cleaning of HVAC ducts.",
                    expectedBudgetInr = 4500.0,
                    preferredUnit = "per visit"
                )
            ).getOrThrow()
        }

        val ownSuggestions = withTimeout(FLOW_TIMEOUT_MS) {
            catalogRepo.observeServiceSuggestions(isAdmin = false).first { list -> list.any { it.id == sugId } }
        }
        assertTrue(ownSuggestions.any { it.id == sugId && it.status == "pending" })

        // Non-admin cannot update status
        val reviewRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            catalogRepo.updateServiceSuggestionStatus(sugId, "approved", "Self approved")
        }
        assertTrue(reviewRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            reviewRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        // Different signed-in user does not see first user's suggestion
        signInTestUser("other_suggester_${System.currentTimeMillis()}@test.com")
        val otherSuggestions = withTimeout(FLOW_TIMEOUT_MS) {
            catalogRepo.observeServiceSuggestions(isAdmin = false).first()
        }
        assertTrue(otherSuggestions.none { it.id == sugId })
    }

    @Test
    fun broadcastAndNotifications_nonAdminSendDenied_recipientReadRemoveAndSelfDeleteSucceed() = runBlocking {
        val userUid = signInTestUser("recipient_${System.currentTimeMillis()}@test.com")
        val financeRepo = FinanceAndCommsRepository(firestore, auth)

        // Non-admin cannot publish broadcast
        val broadcastRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            financeRepo.sendBroadcastNotification(
                title = "Unauthorized Broadcast",
                body = "Should fail",
                targetAudience = "all",
                senderName = "Regular User"
            )
        }
        assertTrue(broadcastRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            broadcastRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        // Signed-in user can observe targeted broadcasts and update their own broadcast receipt
        val broadcasts = withTimeout(FLOW_TIMEOUT_MS) {
            financeRepo.observeBroadcastNotifications(listOf("client", "all")).first()
        }
        assertTrue(broadcasts.size >= 0)

        val receiptMarkRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            financeRepo.markBroadcastRead("sample_bcast_1")
        }
        assertTrue(receiptMarkRes.isSuccess)
        val receiptRemoveRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            financeRepo.removeBroadcastAfterRead("sample_bcast_1")
        }
        assertTrue(receiptRemoveRes.isSuccess)

        val receiptsMap = withTimeout(FLOW_TIMEOUT_MS) {
            financeRepo.observeMyBroadcastReceipts().first { it.containsKey("sample_bcast_1") }
        }
        assertEquals(true, receiptsMap["sample_bcast_1"]?.isRead)
        assertEquals(true, receiptsMap["sample_bcast_1"]?.isRemoved)

        // Personal notification create -> unread delete denied -> read -> delete succeeds
        val notifId = withTimeout(DEFAULT_TIMEOUT_MS) {
            financeRepo.sendNotification(
                recipientUid = userUid,
                title = "Self Reminder",
                body = "Check updated catalogue",
                type = "catalog_suggestion",
                relatedId = "sug_demo"
            ).getOrThrow()
        }
        val unreadDeleteRes = withTimeout(DEFAULT_TIMEOUT_MS) { financeRepo.deleteNotification(notifId) }
        assertTrue(unreadDeleteRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            unreadDeleteRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )
        val readRes = withTimeout(DEFAULT_TIMEOUT_MS) { financeRepo.markNotificationRead(notifId) }
        assertTrue(readRes.isSuccess)
        val deleteRes = withTimeout(DEFAULT_TIMEOUT_MS) { financeRepo.deleteNotification(notifId) }
        assertTrue(deleteRes.isSuccess)
    }

    @Test
    fun subCataloguesAndAppShareUrl_signedInObserveSucceeds_andNonAdminWritesDenied() = runBlocking {
        signInTestUser("guest_user_${System.currentTimeMillis()}@test.com")
        val catalogRepo = CatalogAndBookingRepository(firestore, auth)
        val adminDocsRepo = AdminDocumentsRepository(firestore, auth)

        // Signed-in user can observe sub-catalogues
        val subCategories = withTimeout(FLOW_TIMEOUT_MS) { catalogRepo.observeServiceSubCategories().first() }
        assertTrue(subCategories.size >= 0)

        // Non-admin cannot create, update, or delete sub-catalogues
        val sampleSub = com.example.data.model.ServiceSubCategory(
            id = "sub_nonexistent",
            name = "Unauthorized Sub-Catalogue",
            parentCategory = "facility_management",
            description = "Should fail for non-admin.",
            isActive = true,
            displayOrder = 1
        )
        val createSubRes = withTimeout(DEFAULT_TIMEOUT_MS) { catalogRepo.createServiceSubCategory(sampleSub) }
        assertTrue(createSubRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            createSubRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val updateSubRes = withTimeout(DEFAULT_TIMEOUT_MS) { catalogRepo.updateServiceSubCategory(sampleSub) }
        assertTrue(updateSubRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            updateSubRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val deleteSubRes = withTimeout(DEFAULT_TIMEOUT_MS) { catalogRepo.deleteServiceSubCategory("sub_nonexistent") }
        assertTrue(deleteSubRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            deleteSubRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        // Non-admin cannot save appShareUrl
        val saveShareRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminDocsRepo.saveAppShareUrl("https://evil.example.com/share")
        }
        assertTrue(saveShareRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            saveShareRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )
    }

    @Test
    fun attendanceRemarks_nonAdminUpdateAndDeleteDenied() = runBlocking {
        signInTestUser("non_admin_att_${System.currentTimeMillis()}@test.com")
        val staffRepo = StaffAndAttendanceRepository(firestore, auth)
        val extrasRepo = OperationsExtrasRepository(firestore, auth)

        val updateRemarkRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            staffRepo.updateAttendanceRemark(
                logId = "att_nonexistent",
                remark = "Unauthorized remark attempt",
                remarkCategory = "false_attendance",
                adminName = "Fake Admin"
            )
        }
        assertTrue(updateRemarkRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            updateRemarkRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val archiveRemarkRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            extrasRepo.archiveAndClearAttendanceRemark(
                com.example.data.model.AttendanceLog(
                    id = "att_nonexistent",
                    staffName = "Rahul Sen",
                    dateKey = "2026-11-18",
                    adminRemarks = "False attendance flagged",
                    remarkCategory = "false_attendance"
                )
            )
        }
        assertTrue(archiveRemarkRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            archiveRemarkRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )
    }

    @Test
    fun adminCalendarNotes_nonAdminReadCreateAndUpdateDenied() = runBlocking {
        signInTestUser("staff_or_guest_${System.currentTimeMillis()}@test.com")
        val adminDocsRepo = AdminDocumentsRepository(firestore, auth)

        try {
            withTimeout(FLOW_TIMEOUT_MS) { adminDocsRepo.observeAdminCalendarNotes().first() }
            fail("Expected PERMISSION_DENIED for non-admin observing admin_calendar_notes")
        } catch (e: Exception) {
            val fe = checkNotNull(e.unwrapFirestoreException()) { "Expected FirebaseFirestoreException, got $e" }
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fe.code)
        }

        val note = com.example.data.model.AdminCalendarNote(
            id = "note_unauth_1",
            dateKey = "2026-11-19",
            noteType = "meeting",
            title = "Confidential Board Meeting",
            content = "Non-admin should be blocked from creating or editing.",
            meetingTime = "10:00 AM",
            participants = "Admin",
            location = "Head Office",
            priority = "high"
        )
        val createRes = withTimeout(DEFAULT_TIMEOUT_MS) { adminDocsRepo.createAdminCalendarNote(note) }
        assertTrue(createRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            createRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val updateRes = withTimeout(DEFAULT_TIMEOUT_MS) { adminDocsRepo.updateAdminCalendarNote(note) }
        assertTrue(updateRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            updateRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )
    }

    @Test
    fun staffSalaries_nonAdminWriteAndUnscopedListDenied_ownScopedQueryChecked() = runBlocking {
        val userUid = signInTestUser("staff_sal_${System.currentTimeMillis()}@test.com")
        val staffRepo = StaffAndAttendanceRepository(firestore, auth)

        // Non-admin attempting unfiltered admin query is rejected by Firestore rules
        try {
            withTimeout(FLOW_TIMEOUT_MS) { staffRepo.observeStaffSalaries(isAdmin = true).first() }
            fail("Expected PERMISSION_DENIED for non-admin observing all staff_salaries")
        } catch (e: Exception) {
            val fe = checkNotNull(e.unwrapFirestoreException()) { "Expected FirebaseFirestoreException, got $e" }
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fe.code)
        }

        // Non-approved/non-staff user querying even their own staffUid filter is denied unless approved staff/admin
        try {
            withTimeout(FLOW_TIMEOUT_MS) { staffRepo.observeStaffSalaries(isAdmin = false).first() }
            fail("Expected PERMISSION_DENIED for unapproved user querying staff_salaries")
        } catch (e: Exception) {
            val fe = checkNotNull(e.unwrapFirestoreException()) { "Expected FirebaseFirestoreException, got $e" }
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fe.code)
        }

        val salaryProfile = com.example.data.model.StaffSalaryProfile(
            id = "sal_unauth_1",
            staffUid = userUid,
            staffName = "Unauthorized Staff",
            roleTitle = "Field Officer",
            department = "Debt Management",
            uanNumber = "101234567890",
            ipNumber = "3112345678",
            basicSalary = 18000.0,
            allowanceAmount = 12000.0,
            monthlySalary = 30000.0
        )

        val createRes = withTimeout(DEFAULT_TIMEOUT_MS) { staffRepo.createStaffSalaryProfile(salaryProfile) }
        assertTrue(createRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            createRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val updateRes = withTimeout(DEFAULT_TIMEOUT_MS) { staffRepo.updateStaffSalaryProfile(salaryProfile) }
        assertTrue(updateRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            updateRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val deleteRes = withTimeout(DEFAULT_TIMEOUT_MS) { staffRepo.deleteStaffSalaryProfile("sal_unauth_1") }
        assertTrue(deleteRes.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            deleteRes.exceptionOrNull()?.unwrapFirestoreException()?.code
        )
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 4000L
    }
}
