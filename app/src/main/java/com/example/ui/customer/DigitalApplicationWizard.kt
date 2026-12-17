package com.example.ui.customer

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.model.FinancingApplication
import com.example.model.Product
import com.example.model.UserProfile
import com.example.model.calculateFinancingTerms
import com.example.model.formatPhp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningOrange
import com.example.ui.theme.WarningOrangeContainer
import java.io.File

private fun createTempDocumentUri(context: Context): Uri {
    val dir = File(context.cacheDir, "documents").apply { mkdirs() }
    val file = File(dir, "doc_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DigitalApplicationWizard(
    product: Product,
    initialFinancing: Boolean,
    profile: UserProfile?,
    isBusy: Boolean,
    onSubmit: (
        fullName: String,
        email: String,
        phone: String,
        address: String,
        birthDate: String,
        purchaseOption: String,
        downPaymentPhp: Double,
        monthlyAmortizationPhp: Double,
        termMonths: Int,
        checklist: List<String>,
        uploadedDocs: List<Pair<String, String>>,
        onDone: (FinancingApplication) -> Unit,
    ) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(1) }
    var submittedApp by remember { mutableStateOf<FinancingApplication?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Step 1 fields
    var fullName by remember(profile) { mutableStateOf(profile?.fullName.orEmpty()) }
    var birthDate by remember(profile) { mutableStateOf(profile?.birthDate.orEmpty()) }
    var address by remember(profile) { mutableStateOf(profile?.address.orEmpty()) }
    var phone by remember(profile) { mutableStateOf(profile?.mobileNumber.orEmpty()) }
    var email by remember(profile) { mutableStateOf(profile?.email.orEmpty()) }

    // Step 2 fields
    val options = remember(product) {
        buildList {
            add("Cash Purchase" to 0)
            if (product.financingEligible) {
                if (product.maxTermMonths >= 6) add("6 Months Installment" to 6)
                if (product.maxTermMonths >= 12) add("12 Months Installment" to 12)
                if (product.maxTermMonths >= 24) add("24 Months Installment" to 24)
            }
        }
    }
    var selectedOption by remember(product, initialFinancing) {
        mutableStateOf(
            if (initialFinancing && product.financingEligible) {
                options.firstOrNull { it.second > 0 } ?: options.first()
            } else {
                options.first()
            }
        )
    }

    // Step 3 fields
    val requiredDocs = remember(selectedOption) {
        if (selectedOption.second == 0) {
            listOf("Valid Government ID")
        } else {
            listOf("Valid Government ID", "Proof of Income", "Proof of Billing")
        }
    }
    val uploadedDocs = remember { mutableStateMapOf<String, Uri>() }
    var activeDocSlot by remember { mutableStateOf("Valid Government ID") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            uploadedDocs[activeDocSlot] = uri
            validationError = null
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            uploadedDocs[activeDocSlot] = uri
            validationError = null
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempDocumentUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            validationError = "Camera permission is required to capture a document photo. You can also upload from your gallery."
        }
    }

    BackHandler {
        if (step > 1 && submittedApp == null) {
            step -= 1
        } else {
            onClose()
        }
    }

    val (downPayment, monthly) = remember(product, selectedOption) {
        if (selectedOption.second == 0) {
            product.pricePhp to 0.0
        } else {
            calculateFinancingTerms(product.pricePhp, product.minDownPaymentPercent, selectedOption.second)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (selectedOption.second > 0) "Financing Application" else "Digital Purchase",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Step $step of 5",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (step > 1 && submittedApp == null) step -= 1 else onClose()
                        },
                        modifier = Modifier.testTag("wizard_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LinearProgressIndicator(
                    progress = { step / 5f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )

                if (validationError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = validationError!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                when (step) {
                    1 -> {
                        Text("Step 1: Personal Information", style = MaterialTheme.typography.headlineSmall)
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Name *") },
                            modifier = Modifier.fillMaxWidth().testTag("wizard_name_input"),
                        )
                        OutlinedTextField(
                            value = birthDate,
                            onValueChange = { birthDate = it },
                            label = { Text("Birth Date (YYYY-MM-DD, optional)") },
                            placeholder = { Text("1995-05-14") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Mobile Number *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth().testTag("wizard_phone_input"),
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email Address *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Complete Address *") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("wizard_address_input"),
                        )
                        Button(
                            onClick = {
                                when {
                                    fullName.trim().length < 2 -> validationError = "Please enter your full name."
                                    phone.trim().length < 7 -> validationError = "Please enter a valid mobile number."
                                    email.trim().length < 5 -> validationError = "Please enter a valid email address."
                                    address.trim().length < 5 -> validationError = "Please enter your complete address."
                                    else -> {
                                        validationError = null
                                        step = 2
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("wizard_step1_next"),
                        ) { Text("Continue to Product Options") }
                    }

                    2 -> {
                        Text("Step 2: Product & Payment Option", style = MaterialTheme.typography.headlineSmall)
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(product.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = formatPhp(product.pricePhp),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Category: ${product.category} • Stock: ${product.stockCount} available",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Text("Select Purchase Option", style = MaterialTheme.typography.titleSmall)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            options.forEach { option ->
                                val selected = option == selectedOption
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedOption = option },
                                    label = { Text(option.first) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Estimated Payment Breakdown", style = MaterialTheme.typography.labelLarge)
                                Text("Initial / Down Payment: ${formatPhp(downPayment)}", style = MaterialTheme.typography.bodyMedium)
                                if (selectedOption.second > 0) {
                                    Text(
                                        text = "Monthly Amortization (${selectedOption.second} mos): ${formatPhp(monthly)} / mo",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { step = 1 },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) { Text("Back") }
                            Button(
                                onClick = { step = 3 },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("wizard_step2_next"),
                            ) { Text("Documents") }
                        }
                    }

                    3 -> {
                        Text("Step 3: Required Documents", style = MaterialTheme.typography.headlineSmall)
                        val missingCount = requiredDocs.count { !uploadedDocs.containsKey(it) }
                        Surface(
                            color = if (missingCount == 0) SuccessGreenContainer else WarningOrangeContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (missingCount == 0) Icons.Filled.CheckCircle else Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = if (missingCount == 0) SuccessGreen else WarningOrange,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (missingCount == 0) {
                                        "All ${requiredDocs.size} required documents attached."
                                    } else {
                                        "$missingCount missing requirement(s). Capture or upload clear photos."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (missingCount == 0) SuccessGreen else WarningOrange,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        requiredDocs.forEach { docName ->
                            val uri = uploadedDocs[docName]
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(
                                    1.dp,
                                    if (uri != null) SuccessGreen else MaterialTheme.colorScheme.outlineVariant
                                ),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(docName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = if (uri != null) "Attached" else "Missing",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (uri != null) SuccessGreen else WarningOrange,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    if (uri != null) {
                                        AsyncImage(
                                            model = uri,
                                            contentDescription = "$docName preview",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(120.dp)
                                                .clip(RoundedCornerShape(10.dp)),
                                            contentScale = ContentScale.Crop,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                activeDocSlot = docName
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.CAMERA
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) {
                                                    val outUri = createTempDocumentUri(context)
                                                    pendingCameraUri = outUri
                                                    cameraLauncher.launch(outUri)
                                                } else {
                                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                                }
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                        ) {
                                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Camera")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                activeDocSlot = docName
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                        ) {
                                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Upload")
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { step = 2 },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) { Text("Back") }
                            Button(
                                onClick = {
                                    validationError = null
                                    step = 4
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("wizard_step3_next"),
                            ) { Text("Review") }
                        }
                    }

                    4 -> {
                        Text("Step 4: Review Application", style = MaterialTheme.typography.headlineSmall)
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Applicant Details", style = MaterialTheme.typography.titleSmall)
                                    TextButton(onClick = { step = 1 }) { Text("Edit") }
                                }
                                Text("Name: $fullName", style = MaterialTheme.typography.bodyMedium)
                                Text("Phone: $phone", style = MaterialTheme.typography.bodyMedium)
                                Text("Email: $email", style = MaterialTheme.typography.bodyMedium)
                                Text("Address: $address", style = MaterialTheme.typography.bodyMedium)
                                HorizontalDivider()
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Order & Financing", style = MaterialTheme.typography.titleSmall)
                                    TextButton(onClick = { step = 2 }) { Text("Edit") }
                                }
                                Text("Product: ${product.name}", style = MaterialTheme.typography.bodyMedium)
                                Text("Price: ${formatPhp(product.pricePhp)}", style = MaterialTheme.typography.bodyMedium)
                                Text("Option: ${selectedOption.first}", style = MaterialTheme.typography.bodyMedium)
                                Text("Down Payment: ${formatPhp(downPayment)}", style = MaterialTheme.typography.bodyMedium)
                                if (selectedOption.second > 0) {
                                    Text("Monthly: ${formatPhp(monthly)} x ${selectedOption.second} mos", style = MaterialTheme.typography.bodyMedium)
                                }
                                HorizontalDivider()
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Documents Attached", style = MaterialTheme.typography.titleSmall)
                                    TextButton(onClick = { step = 3 }) { Text("Edit") }
                                }
                                Text("${uploadedDocs.size} of ${requiredDocs.size} documents attached", style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        Text(
                            text = "Note: Submitting this application sends it to LYR branch officers for formal verification. Applications are never auto-approved.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { step = 3 },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) { Text("Back") }
                            Button(
                                onClick = {
                                    val docsPayload = uploadedDocs.entries.map { (docType, uri) ->
                                        docType to "${docType.replace(" ", "_")}.jpg|$uri"
                                    }
                                    onSubmit(
                                        fullName,
                                        email,
                                        phone,
                                        address,
                                        birthDate,
                                        selectedOption.first,
                                        downPayment,
                                        monthly,
                                        selectedOption.second,
                                        requiredDocs,
                                        docsPayload,
                                    ) { created ->
                                        submittedApp = created
                                        step = 5
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("wizard_submit_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary, contentColor = Color.White),
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Text("Submit Application")
                                }
                            }
                        }
                    }

                    5 -> {
                        val app = submittedApp
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Submitted",
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(56.dp),
                                )
                                Text("Application Submitted!", style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    text = app?.referenceNumber ?: "LYR-2026",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Your application for ${product.name} is now in 'Submitted' status. Our branch team will review your documents and notify you of updates.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = onClose,
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("wizard_done_button"),
                                ) { Text("View My Applications") }
                            }
                        }
                    }
                }
            }
        }
    }
}
