package com.example.viewmodel

import android.content.Context
import com.example.R
import com.example.ai.QuestionAiService
import com.example.ai.ScheduleAiService
import com.example.data.local.NeetOsDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.document.PdfDocumentProcessor
import com.example.repository.OfficialSyllabusRepository
import com.example.repository.SharedResourcesRepository
import com.example.repository.StudentDataRepository
import com.google.firebase.firestore.FirebaseFirestore

class AppDependencies(context: Context) {
    private val appContext = context.applicationContext

    // CRITICAL: Always resolve the provisioned named database ID (never parameterless getInstance()).
    val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    val database: NeetOsDatabase = NeetOsDatabase.getInstance(appContext)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val pdfProcessor: PdfDocumentProcessor = PdfDocumentProcessor(appContext)

    val officialSyllabusRepository = OfficialSyllabusRepository(firestore, database.neetOsDao())
    val sharedResourcesRepository = SharedResourcesRepository(firestore, database.neetOsDao())
    val studentDataRepository = StudentDataRepository(firestore, database.neetOsDao())

    val scheduleAiService = ScheduleAiService(studentDataRepository)
    val questionAiService = QuestionAiService(studentDataRepository)
}
