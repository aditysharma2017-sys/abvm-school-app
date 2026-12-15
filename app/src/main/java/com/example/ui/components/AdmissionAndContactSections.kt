package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.model.SchoolPortalUrls
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalAbvmColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdmissionEnquirySection(
    onSubmitEnquiry: (studentName: String, parentName: String, phone: String, className: String, note: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalAbvmColors.current
    val strings = LocalAppStrings.current

    var studentName by rememberSaveable { mutableStateOf("") }
    var parentName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var selectedClassIdx by rememberSaveable { mutableIntStateOf(0) }
    var villageNote by rememberSaveable { mutableStateOf("") }
    var showValidationError by rememberSaveable { mutableStateOf(false) }

    val selectedClass = strings.classOptions.getOrElse(selectedClassIdx) {
        strings.classOptions.firstOrNull().orEmpty()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = strings.sectionAdmissionTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = strings.sectionAdmissionSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admission_enquiry_card"),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, extended.cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = extended.cardBorder,
                    focusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.65f)
                )

                OutlinedTextField(
                    value = studentName,
                    onValueChange = {
                        studentName = it
                        showValidationError = false
                    },
                    label = { Text(strings.fieldStudentName) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("enquiry_student_name_input")
                )

                OutlinedTextField(
                    value = parentName,
                    onValueChange = {
                        parentName = it
                        showValidationError = false
                    },
                    label = { Text(strings.fieldParentName) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("enquiry_parent_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { input ->
                        phone = input.filter { it.isDigit() || it == '+' }.take(13)
                        showValidationError = false
                    },
                    label = { Text(strings.fieldPhone) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("enquiry_phone_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.fieldClassApplying,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        strings.classOptions.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = selectedClassIdx == idx,
                                onClick = { selectedClassIdx = idx },
                                modifier = Modifier.testTag("enquiry_class_chip_$idx"),
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = villageNote,
                    onValueChange = { villageNote = it },
                    label = { Text(strings.fieldMessage) },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("enquiry_message_input")
                )

                if (showValidationError) {
                    Text(
                        text = strings.enquiryValidationError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        val digits = phone.filter { it.isDigit() }
                        if (studentName.isBlank() || parentName.isBlank() || digits.length < 10) {
                            showValidationError = true
                        } else {
                            showValidationError = false
                            onSubmitEnquiry(
                                studentName.trim(),
                                parentName.trim(),
                                phone.trim(),
                                selectedClass,
                                villageNote.trim()
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("submit_admission_enquiry_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.goldAccent,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.actionSubmitEnquiry,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun ContactUsSatelliteSection(
    latitude: Double,
    longitude: Double,
    onOpenWhatsApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalAbvmColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = strings.sectionContactUs,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("contact_us_satellite_card"),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, extended.cardBorder)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Keyless Interactive Satellite Map (Esri World Imagery + Labels — No Google Maps API key needed)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .testTag("satellite_map_container")
                ) {
                    val mapHtml = buildKeylessSatelliteMapHtml(
                        lat = latitude,
                        lng = longitude,
                        pinLabel = "Amar Bhartiya Vidhya Mandir H.S. School"
                    )
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    loadsImagesAutomatically = true
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                }
                                webViewClient = WebViewClient()
                                setOnTouchListener { v, event ->
                                    when (event.actionMasked) {
                                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                            v.parent?.requestDisallowInterceptTouchEvent(true)
                                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                            v.parent?.requestDisallowInterceptTouchEvent(false)
                                    }
                                    false
                                }
                                tag = "$latitude,$longitude"
                                loadDataWithBaseURL(
                                    "https://server.arcgisonline.com/",
                                    mapHtml,
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            }
                        },
                        update = { webView ->
                            val key = "$latitude,$longitude"
                            if (webView.tag != key) {
                                webView.tag = key
                                webView.loadDataWithBaseURL(
                                    "https://server.arcgisonline.com/",
                                    mapHtml,
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            }
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ContactLineItem(
                        icon = Icons.Filled.LocationOn,
                        label = strings.labelAddress,
                        value = "${strings.schoolFullName}, ${strings.schoolAddress}"
                    )
                    ContactLineItem(
                        icon = Icons.Filled.Phone,
                        label = strings.labelWhatsAppHelpdesk,
                        value = "+91 ${SchoolPortalUrls.WHATSAPP_PHONE_LOCAL}"
                    )
                    ContactLineItem(
                        icon = Icons.Filled.Email,
                        label = "Email",
                        value = SchoolPortalUrls.SCHOOL_EMAIL
                    )

                    HorizontalDivider(color = extended.cardBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val dialIntent = Intent(
                                    Intent.ACTION_DIAL,
                                    Uri.parse("tel:+91${SchoolPortalUrls.WHATSAPP_PHONE_LOCAL}")
                                )
                                runCatching { context.startActivity(dialIntent) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("contact_call_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, extended.cardBorder),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.actionCallSchool,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = onOpenWhatsApp,
                            modifier = Modifier
                                .weight(1.1f)
                                .height(48.dp)
                                .testTag("contact_whatsapp_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extended.holidayText,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_whatsapp),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = strings.actionWhatsAppChat,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = {
                                val geoUri = Uri.parse(
                                    "geo:$latitude,$longitude?q=$latitude,$longitude(Amar+Bhartiya+Vidhya+Mandir+H.S.+School)"
                                )
                                val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
                                runCatching { context.startActivity(mapIntent) }.onFailure {
                                    val fallback = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse(SchoolPortalUrls.MAPS_QUERY)
                                    )
                                    runCatching { context.startActivity(fallback) }
                                }
                            },
                            modifier = Modifier
                                .weight(1.15f)
                                .height(48.dp)
                                .testTag("contact_open_maps_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Map,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.actionOpenGoogleMaps,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Self-contained interactive satellite tile map using Esri World Imagery + Place/Road labels.
 * Requires ZERO API keys and ZERO external JS CDNs, so it never shows Google Maps API errors.
 */
private fun buildKeylessSatelliteMapHtml(
    lat: Double,
    lng: Double,
    pinLabel: String
): String {
    val safeLabel = pinLabel.replace("<", "").replace(">", "").replace("'", "\\'")
    return """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no"/>
<style>
  html, body { margin:0; padding:0; width:100%; height:100%; overflow:hidden; background:#0c2229; font-family:sans-serif; touch-action:none; }
  #map { position:relative; width:100%; height:100%; overflow:hidden; cursor:grab; }
  #tiles, #labels { position:absolute; left:0; top:0; width:100%; height:100%; pointer-events:none; }
  .tile { position:absolute; width:256px; height:256px; user-select:none; -webkit-user-drag:none; }
  #pin {
    position:absolute; transform:translate(-50%, -100%); pointer-events:none;
    display:flex; flex-direction:column; align-items:center; z-index:10;
  }
  .pin-label {
    background:rgba(15,76,92,0.92); color:#fff; font-size:11px; font-weight:700;
    padding:4px 8px; border-radius:8px; border:1px solid #E07A16;
    white-space:nowrap; margin-bottom:4px; box-shadow:0 2px 6px rgba(0,0,0,0.45);
  }
  .pin-dot {
    width:18px; height:18px; border-radius:50% 50% 50% 0; background:#E07A16;
    border:2.5px solid #ffffff; transform:rotate(-45deg);
    box-shadow:0 2px 8px rgba(0,0,0,0.55);
  }
  .controls {
    position:absolute; right:10px; bottom:10px; z-index:20;
    display:flex; flex-direction:column; gap:6px;
  }
  .ctrl-btn {
    width:34px; height:34px; border-radius:10px; border:none;
    background:rgba(255,255,255,0.94); color:#0F4C5C; font-size:18px; font-weight:700;
    box-shadow:0 2px 6px rgba(0,0,0,0.35); display:flex; align-items:center; justify-content:center;
  }
  .ctrl-btn:active { background:#e2e8f0; }
</style>
</head>
<body>
<div id="map">
  <div id="tiles"></div>
  <div id="labels"></div>
  <div id="pin">
    <div class="pin-label">$safeLabel</div>
    <div class="pin-dot"></div>
  </div>
  <div class="controls">
    <button class="ctrl-btn" id="zoomIn" aria-label="Zoom in">+</button>
    <button class="ctrl-btn" id="zoomOut" aria-label="Zoom out">&minus;</button>
    <button class="ctrl-btn" id="recenter" aria-label="Center">&#8982;</button>
  </div>
</div>
<script>
(function() {
  var homeLat = $lat, homeLng = $lng;
  var centerLat = homeLat, centerLng = homeLng, zoom = 15;
  var minZoom = 10, maxZoom = 18;
  var mapEl = document.getElementById('map');
  var tilesEl = document.getElementById('tiles');
  var labelsEl = document.getElementById('labels');
  var pinEl = document.getElementById('pin');

  function latLngToWorld(lat, lng, z) {
    var s = Math.pow(2, z) * 256;
    var x = (lng + 180) / 360 * s;
    var rad = lat * Math.PI / 180;
    var y = (1 - Math.log(Math.tan(rad) + 1 / Math.cos(rad)) / Math.PI) / 2 * s;
    return { x: x, y: y };
  }

  function worldToLatLng(wx, wy, z) {
    var s = Math.pow(2, z) * 256;
    var lng = wx / s * 360 - 180;
    var n = Math.PI - 2 * Math.PI * wy / s;
    var lat = 180 / Math.PI * Math.atan(0.5 * (Math.exp(n) - Math.exp(-n)));
    return { lat: lat, lng: lng };
  }

  function render() {
    var w = mapEl.clientWidth || 360;
    var h = mapEl.clientHeight || 230;
    var cWorld = latLngToWorld(centerLat, centerLng, zoom);
    var originX = cWorld.x - w / 2;
    var originY = cWorld.y - h / 2;
    var maxTile = Math.pow(2, zoom);

    var startX = Math.floor(originX / 256);
    var endX = Math.floor((originX + w) / 256);
    var startY = Math.floor(originY / 256);
    var endY = Math.floor((originY + h) / 256);

    tilesEl.innerHTML = '';
    labelsEl.innerHTML = '';

    for (var tx = startX; tx <= endX; tx++) {
      for (var ty = startY; ty <= endY; ty++) {
        if (ty < 0 || ty >= maxTile) continue;
        var wrapX = ((tx % maxTile) + maxTile) % maxTile;
        var left = Math.round(tx * 256 - originX);
        var top = Math.round(ty * 256 - originY);

        var img = document.createElement('img');
        img.className = 'tile';
        img.style.left = left + 'px';
        img.style.top = top + 'px';
        img.src = 'https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/' + zoom + '/' + ty + '/' + wrapX;
        tilesEl.appendChild(img);

        var lbl = document.createElement('img');
        lbl.className = 'tile';
        lbl.style.left = left + 'px';
        lbl.style.top = top + 'px';
        lbl.src = 'https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/' + zoom + '/' + ty + '/' + wrapX;
        labelsEl.appendChild(lbl);
      }
    }

    var pWorld = latLngToWorld(homeLat, homeLng, zoom);
    pinEl.style.left = (pWorld.x - originX) + 'px';
    pinEl.style.top = (pWorld.y - originY) + 'px';
  }

  var dragging = false, lastX = 0, lastY = 0;
  function startDrag(x, y) { dragging = true; lastX = x; lastY = y; }
  function moveDrag(x, y) {
    if (!dragging) return;
    var dx = x - lastX, dy = y - lastY;
    lastX = x; lastY = y;
    var cw = latLngToWorld(centerLat, centerLng, zoom);
    var next = worldToLatLng(cw.x - dx, cw.y - dy, zoom);
    centerLat = Math.max(-80, Math.min(80, next.lat));
    centerLng = next.lng;
    render();
  }
  function endDrag() { dragging = false; }

  mapEl.addEventListener('touchstart', function(e) {
    if (e.target.classList.contains('ctrl-btn')) return;
    if (e.touches.length === 1) startDrag(e.touches[0].clientX, e.touches[0].clientY);
  }, { passive: true });
  mapEl.addEventListener('touchmove', function(e) {
    if (e.touches.length === 1) { moveDrag(e.touches[0].clientX, e.touches[0].clientY); e.preventDefault(); }
  }, { passive: false });
  mapEl.addEventListener('touchend', endDrag);
  mapEl.addEventListener('mousedown', function(e) {
    if (e.target.classList.contains('ctrl-btn')) return;
    startDrag(e.clientX, e.clientY);
  });
  window.addEventListener('mousemove', function(e) { moveDrag(e.clientX, e.clientY); });
  window.addEventListener('mouseup', endDrag);

  document.getElementById('zoomIn').addEventListener('click', function() {
    if (zoom < maxZoom) { zoom++; render(); }
  });
  document.getElementById('zoomOut').addEventListener('click', function() {
    if (zoom > minZoom) { zoom--; render(); }
  });
  document.getElementById('recenter').addEventListener('click', function() {
    centerLat = homeLat; centerLng = homeLng; zoom = 15; render();
  });

  window.addEventListener('resize', render);
  render();
})();
</script>
</body>
</html>
    """.trimIndent()
}

@Composable
private fun ContactLineItem(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
