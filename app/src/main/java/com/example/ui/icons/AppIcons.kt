package com.example.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private val BlackBrush = SolidColor(Color.Black)

private fun vec(
    name: String,
    vararg paths: String,
    autoMirror: Boolean = false,
    evenOdd: Boolean = false
): ImageVector {
    val fillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    )
    paths.forEach { d ->
        builder.addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            pathFillType = fillType,
            fill = BlackBrush
        )
    }
    return builder.build()
}

private var _am_Chat: ImageVector? = null
val Icons.AutoMirrored.Filled.Chat: ImageVector
    get() = _am_Chat ?: vec("Chat", "M20,2L4,2c-1.1,0,-1.99,0.9,-1.99,2L2,22l4,-4h14c1.1,0,2,-0.9,2,-2L22,4c0,-1.1,-0.9,-2,-2,-2ZM6,9h12v2L6,11L6,9ZM14,14L6,14v-2h8v2ZM18,8L6,8L6,6h12v2Z", autoMirror = true).also { _am_Chat = it }
private var _am_Logout: ImageVector? = null
val Icons.AutoMirrored.Filled.Logout: ImageVector
    get() = _am_Logout ?: vec("Logout", "M17,7l-1.41,1.41L18.17,11H8v2h10.17l-2.58,2.58L17,17l5,-5ZM4,5h8V3H4c-1.1,0,-2,0.9,-2,2v14c0,1.1,0.9,2,2,2h8v-2H4V5Z", autoMirror = true).also { _am_Logout = it }
private var _am_ReceiptLong: ImageVector? = null
val Icons.AutoMirrored.Filled.ReceiptLong: ImageVector
    get() = _am_ReceiptLong ?: vec("ReceiptLong", "M19.5,3.5L18,2l-1.5,1.5L15,2l-1.5,1.5L12,2l-1.5,1.5L9,2L7.5,3.5L6,2v14H3v3c0,1.66,1.34,3,3,3h12c1.66,0,3,-1.34,3,-3V2L19.5,3.5ZM19,19c0,0.55,-0.45,1,-1,1s-1,-0.45,-1,-1v-3H8V5h11V19Z", "M9,7h6v2h-6Z", "M16,7h2v2h-2Z", "M9,10h6v2h-6Z", "M16,10h2v2h-2Z", autoMirror = true).also { _am_ReceiptLong = it }
private var _AccountBalance: ImageVector? = null
val Icons.Filled.AccountBalance: ImageVector
    get() = _AccountBalance ?: vec("AccountBalance", "M4,10h3v7h-3Z", "M10.5,10h3v7h-3Z", "M2,19h20v3h-20Z", "M17,10h3v7h-3Z", "M12,1l-10,5l0,2l20,0l0,-2Z").also { _AccountBalance = it }
private var _AccountBalanceWallet: ImageVector? = null
val Icons.Filled.AccountBalanceWallet: ImageVector
    get() = _AccountBalanceWallet ?: vec("AccountBalanceWallet", "M21,18v1c0,1.1,-0.9,2,-2,2L5,21c-1.11,0,-2,-0.9,-2,-2L3,5c0,-1.1,0.89,-2,2,-2h14c1.1,0,2,0.9,2,2v1h-9c-1.11,0,-2,0.9,-2,2v8c0,1.1,0.89,2,2,2h9ZM12,16h10L22,8L12,8v8ZM16,13.5c-0.83,0,-1.5,-0.67,-1.5,-1.5s0.67,-1.5,1.5,-1.5s1.5,0.67,1.5,1.5s-0.67,1.5,-1.5,1.5Z").also { _AccountBalanceWallet = it }
private var _Analytics: ImageVector? = null
val Icons.Filled.Analytics: ImageVector
    get() = _Analytics ?: vec("Analytics", "M19,3L5,3c-1.1,0,-2,0.9,-2,2v14c0,1.1,0.9,2,2,2h14c1.1,0,2,-0.9,2,-2L21,5c0,-1.1,-0.9,-2,-2,-2ZM9,17L7,17v-5h2v5ZM13,17h-2v-3h2v3ZM13,12h-2v-2h2v2ZM17,17h-2L15,7h2v10Z").also { _Analytics = it }
private var _Apartment: ImageVector? = null
val Icons.Filled.Apartment: ImageVector
    get() = _Apartment ?: vec("Apartment", "M17,11V3H7v4H3v14h8v-4h2v4h8V11H17ZM7,19H5v-2h2V19ZM7,15H5v-2h2V15ZM7,11H5V9h2V11ZM11,15H9v-2h2V15ZM11,11H9V9h2V11ZM11,7H9V5h2V7ZM15,15h-2v-2h2V15ZM15,11h-2V9h2V11ZM15,7h-2V5h2V7ZM19,19h-2v-2h2V19ZM19,15h-2v-2h2V15Z").also { _Apartment = it }
private var _AssignmentTurnedIn: ImageVector? = null
val Icons.Filled.AssignmentTurnedIn: ImageVector
    get() = _AssignmentTurnedIn ?: vec("AssignmentTurnedIn", "M19,3h-4.18C14.4,1.84,13.3,1,12,1c-1.3,0,-2.4,0.84,-2.82,2L5,3c-1.1,0,-2,0.9,-2,2v14c0,1.1,0.9,2,2,2h14c1.1,0,2,-0.9,2,-2L21,5c0,-1.1,-0.9,-2,-2,-2ZM12,3c0.55,0,1,0.45,1,1s-0.45,1,-1,1s-1,-0.45,-1,-1s0.45,-1,1,-1ZM10,17l-4,-4l1.41,-1.41L10,14.17l6.59,-6.59L18,9l-8,8Z").also { _AssignmentTurnedIn = it }
private var _AttachMoney: ImageVector? = null
val Icons.Filled.AttachMoney: ImageVector
    get() = _AttachMoney ?: vec("AttachMoney", "M11.8,10.9c-2.27,-0.59,-3,-1.2,-3,-2.15c0,-1.09,1.01,-1.85,2.7,-1.85c1.78,0,2.44,0.85,2.5,2.1h2.21c-0.07,-1.72,-1.12,-3.3,-3.21,-3.81V3h-3v2.16c-1.94,0.42,-3.5,1.68,-3.5,3.61c0,2.31,1.91,3.46,4.7,4.13c2.5,0.6,3,1.48,3,2.41c0,0.69,-0.49,1.79,-2.7,1.79c-2.06,0,-2.87,-0.92,-2.98,-2.1h-2.2c0.12,2.19,1.76,3.42,3.68,3.83V21h3v-2.15c1.95,-0.37,3.5,-1.5,3.5,-3.55c0,-2.84,-2.43,-3.81,-4.7,-4.4Z").also { _AttachMoney = it }
private var _AudioFile: ImageVector? = null
val Icons.Filled.AudioFile: ImageVector
    get() = _AudioFile ?: vec("AudioFile", "M14,2H6C4.9,2,4.01,2.9,4.01,4L4,20c0,1.1,0.89,2,1.99,2H18c1.1,0,2,-0.9,2,-2V8L14,2ZM16,13h-3v3.75c0,1.24,-1.01,2.25,-2.25,2.25S8.5,17.99,8.5,16.75c0,-1.24,1.01,-2.25,2.25,-2.25c0.46,0,0.89,0.14,1.25,0.38V11h4V13ZM13,9V3.5L18.5,9H13Z").also { _AudioFile = it }
private var _Badge: ImageVector? = null
val Icons.Filled.Badge: ImageVector
    get() = _Badge ?: vec("Badge", "M20,7h-5V4c0,-1.1,-0.9,-2,-2,-2h-2C9.9,2,9,2.9,9,4v3H4C2.9,7,2,7.9,2,9v11c0,1.1,0.9,2,2,2h16c1.1,0,2,-0.9,2,-2V9C22,7.9,21.1,7,20,7ZM9,12c0.83,0,1.5,0.67,1.5,1.5S9.83,15,9,15s-1.5,-0.67,-1.5,-1.5S8.17,12,9,12ZM12,18H6v-0.75c0,-1,2,-1.5,3,-1.5s3,0.5,3,1.5V18ZM13,9h-2V4h2V9ZM18,16.5h-4V15h4V16.5ZM18,13.5h-4V12h4V13.5Z").also { _Badge = it }
private var _BatterySaver: ImageVector? = null
val Icons.Filled.BatterySaver: ImageVector
    get() = _BatterySaver ?: vec("BatterySaver", "M16,4h-2V2h-4v2H8C7.45,4,7,4.45,7,5v16c0,0.55,0.45,1,1,1h8c0.55,0,1,-0.45,1,-1V5C17,4.45,16.55,4,16,4ZM15,14h-2v2h-2v-2H9v-2h2v-2h2v2h2V14Z").also { _BatterySaver = it }
private var _Business: ImageVector? = null
val Icons.Filled.Business: ImageVector
    get() = _Business ?: vec("Business", "M12,7L12,3L2,3v18h20L22,7L12,7ZM6,19L4,19v-2h2v2ZM6,15L4,15v-2h2v2ZM6,11L4,11L4,9h2v2ZM6,7L4,7L4,5h2v2ZM10,19L8,19v-2h2v2ZM10,15L8,15v-2h2v2ZM10,11L8,11L8,9h2v2ZM10,7L8,7L8,5h2v2ZM20,19h-8v-2h2v-2h-2v-2h2v-2h-2L12,9h8v10ZM18,11h-2v2h2v-2ZM18,15h-2v2h2v-2Z").also { _Business = it }
private var _BusinessCenter: ImageVector? = null
val Icons.Filled.BusinessCenter: ImageVector
    get() = _BusinessCenter ?: vec("BusinessCenter", "M10,16v-1L3.01,15L3,19c0,1.11,0.89,2,2,2h14c1.11,0,2,-0.89,2,-2v-4h-7v1h-4ZM20,7h-4.01L15.99,5l-2,-2h-4l-2,2v2L4,7c-1.1,0,-2,0.9,-2,2v3c0,1.11,0.89,2,2,2h6v-2h4v2h6c1.1,0,2,-0.9,2,-2L22,9c0,-1.1,-0.9,-2,-2,-2ZM14,7h-4L10,5h4v2Z").also { _BusinessCenter = it }
private var _CalendarMonth: ImageVector? = null
val Icons.Filled.CalendarMonth: ImageVector
    get() = _CalendarMonth ?: vec("CalendarMonth", "M19,4h-1V2h-2v2H8V2H6v2H5C3.89,4,3.01,4.9,3.01,6L3,20c0,1.1,0.89,2,2,2h14c1.1,0,2,-0.9,2,-2V6C21,4.9,20.1,4,19,4ZM19,20H5V10h14V20ZM9,14H7v-2h2V14ZM13,14h-2v-2h2V14ZM17,14h-2v-2h2V14ZM9,18H7v-2h2V18ZM13,18h-2v-2h2V18ZM17,18h-2v-2h2V18Z").also { _CalendarMonth = it }
private var _CalendarToday: ImageVector? = null
val Icons.Filled.CalendarToday: ImageVector
    get() = _CalendarToday ?: vec("CalendarToday", "M20,3h-1L19,1h-2v2L7,3L7,1L5,1v2L4,3c-1.1,0,-2,0.9,-2,2v16c0,1.1,0.9,2,2,2h16c1.1,0,2,-0.9,2,-2L22,5c0,-1.1,-0.9,-2,-2,-2ZM20,21L4,21L4,8h16v13Z").also { _CalendarToday = it }
private var _Campaign: ImageVector? = null
val Icons.Filled.Campaign: ImageVector
    get() = _Campaign ?: vec("Campaign", "M18,11v2h4v-2h-4ZM16,17.61c0.96,0.71,2.21,1.65,3.2,2.39c0.4,-0.53,0.8,-1.07,1.2,-1.6c-0.99,-0.74,-2.24,-1.68,-3.2,-2.4c-0.4,0.54,-0.8,1.08,-1.2,1.61ZM20.4,5.6c-0.4,-0.53,-0.8,-1.07,-1.2,-1.6c-0.99,0.74,-2.24,1.68,-3.2,2.4c0.4,0.53,0.8,1.07,1.2,1.6c0.96,-0.72,2.21,-1.65,3.2,-2.4ZM4,9c-1.1,0,-2,0.9,-2,2v2c0,1.1,0.9,2,2,2h1v4h2v-4h1l5,3L13,6L8,9L4,9ZM15.5,12c0,-1.33,-0.58,-2.53,-1.5,-3.35v6.69c0.92,-0.81,1.5,-2.01,1.5,-3.34Z").also { _Campaign = it }
private var _Chat: ImageVector? = null
val Icons.Filled.Chat: ImageVector
    get() = _Chat ?: vec("Chat", "M20,2L4,2c-1.1,0,-1.99,0.9,-1.99,2L2,22l4,-4h14c1.1,0,2,-0.9,2,-2L22,4c0,-1.1,-0.9,-2,-2,-2ZM6,9h12v2L6,11L6,9ZM14,14L6,14v-2h8v2ZM18,8L6,8L6,6h12v2Z").also { _Chat = it }
private var _ContentCopy: ImageVector? = null
val Icons.Filled.ContentCopy: ImageVector
    get() = _ContentCopy ?: vec("ContentCopy", "M16,1L4,1c-1.1,0,-2,0.9,-2,2v14h2L4,3h12L16,1ZM19,5L8,5c-1.1,0,-2,0.9,-2,2v14c0,1.1,0.9,2,2,2h11c1.1,0,2,-0.9,2,-2L21,7c0,-1.1,-0.9,-2,-2,-2ZM19,21L8,21L8,7h11v14Z").also { _ContentCopy = it }
private var _Dashboard: ImageVector? = null
val Icons.Filled.Dashboard: ImageVector
    get() = _Dashboard ?: vec("Dashboard", "M3,13h8L11,3L3,3v10ZM3,21h8v-6L3,15v6ZM13,21h8L21,11h-8v10ZM13,3v6h8L21,3h-8Z").also { _Dashboard = it }
private var _DeleteForever: ImageVector? = null
val Icons.Filled.DeleteForever: ImageVector
    get() = _DeleteForever ?: vec("DeleteForever", "M6,19c0,1.1,0.9,2,2,2h8c1.1,0,2,-0.9,2,-2L18,7L6,7v12ZM8.46,11.88l1.41,-1.41L12,12.59l2.12,-2.12l1.41,1.41L13.41,14l2.12,2.12l-1.41,1.41L12,15.41l-2.12,2.12l-1.41,-1.41L10.59,14l-2.13,-2.12ZM15.5,4l-1,-1h-5l-1,1L5,4v2h14L19,4Z").also { _DeleteForever = it }
private var _DeleteOutline: ImageVector? = null
val Icons.Filled.DeleteOutline: ImageVector
    get() = _DeleteOutline ?: vec("DeleteOutline", "M6,19c0,1.1,0.9,2,2,2h8c1.1,0,2,-0.9,2,-2L18,7L6,7v12ZM8,9h8v10L8,19L8,9ZM15.5,4l-1,-1h-5l-1,1L5,4v2h14L19,4Z").also { _DeleteOutline = it }
private var _Description: ImageVector? = null
val Icons.Filled.Description: ImageVector
    get() = _Description ?: vec("Description", "M14,2L6,2c-1.1,0,-1.99,0.9,-1.99,2L4,20c0,1.1,0.89,2,1.99,2L18,22c1.1,0,2,-0.9,2,-2L20,8l-6,-6ZM16,18L8,18v-2h8v2ZM16,14L8,14v-2h8v2ZM13,9L13,3.5L18.5,9L13,9Z").also { _Description = it }
private var _DoneAll: ImageVector? = null
val Icons.Filled.DoneAll: ImageVector
    get() = _DoneAll ?: vec("DoneAll", "M18,7l-1.41,-1.41l-6.34,6.34l1.41,1.41L18,7ZM22.24,5.59L11.66,16.17L7.48,12l-1.41,1.41L11.66,19l12,-12l-1.42,-1.41ZM0.41,13.41L6,19l1.41,-1.41L1.83,12L0.41,13.41Z").also { _DoneAll = it }
private var _EditCalendar: ImageVector? = null
val Icons.Filled.EditCalendar: ImageVector
    get() = _EditCalendar ?: vec("EditCalendar", "M12,22H5c-1.11,0,-2,-0.9,-2,-2L3.01,6c0,-1.1,0.88,-2,1.99,-2h1V2h2v2h8V2h2v2h1c1.1,0,2,0.9,2,2v6h-2v-2H5v10h7V22ZM22.13,16.99l0.71,-0.71c0.39,-0.39,0.39,-1.02,0,-1.41l-0.71,-0.71c-0.39,-0.39,-1.02,-0.39,-1.41,0l-0.71,0.71L22.13,16.99ZM21.42,17.7l-5.3,5.3H14v-2.12l5.3,-5.3L21.42,17.7Z").also { _EditCalendar = it }
private var _Fingerprint: ImageVector? = null
val Icons.Filled.Fingerprint: ImageVector
    get() = _Fingerprint ?: vec("Fingerprint", "M17.81,4.47c-0.08,0,-0.16,-0.02,-0.23,-0.06C15.66,3.42,14,3,12.01,3c-1.98,0,-3.86,0.47,-5.57,1.41c-0.24,0.13,-0.54,0.04,-0.68,-0.2c-0.13,-0.24,-0.04,-0.55,0.2,-0.68C7.82,2.52,9.86,2,12.01,2c2.13,0,3.99,0.47,6.03,1.52c0.25,0.13,0.34,0.43,0.21,0.67c-0.09,0.18,-0.26,0.28,-0.44,0.28ZM3.5,9.72c-0.1,0,-0.2,-0.03,-0.29,-0.09c-0.23,-0.16,-0.28,-0.47,-0.12,-0.7c0.99,-1.4,2.25,-2.5,3.75,-3.27C9.98,4.04,14,4.03,17.15,5.65c1.5,0.77,2.76,1.86,3.75,3.25c0.16,0.22,0.11,0.54,-0.12,0.7c-0.23,0.16,-0.54,0.11,-0.7,-0.12c-0.9,-1.26,-2.04,-2.25,-3.39,-2.94c-2.87,-1.47,-6.54,-1.47,-9.4,0.01c-1.36,0.7,-2.5,1.7,-3.4,2.96c-0.08,0.14,-0.23,0.21,-0.39,0.21ZM9.75,21.79c-0.13,0,-0.26,-0.05,-0.35,-0.15c-0.87,-0.87,-1.34,-1.43,-2.01,-2.64c-0.69,-1.23,-1.05,-2.73,-1.05,-4.34c0,-2.97,2.54,-5.39,5.66,-5.39s5.66,2.42,5.66,5.39c0,0.28,-0.22,0.5,-0.5,0.5s-0.5,-0.22,-0.5,-0.5c0,-2.42,-2.09,-4.39,-4.66,-4.39c-2.57,0,-4.66,1.97,-4.66,4.39c0,1.44,0.32,2.77,0.93,3.85c0.64,1.15,1.08,1.64,1.85,2.42c0.19,0.2,0.19,0.51,0,0.71c-0.11,0.1,-0.24,0.15,-0.37,0.15ZM16.92,19.94c-1.19,0,-2.24,-0.3,-3.1,-0.89c-1.49,-1.01,-2.38,-2.65,-2.38,-4.39c0,-0.28,0.22,-0.5,0.5,-0.5s0.5,0.22,0.5,0.5c0,1.41,0.72,2.74,1.94,3.56c0.71,0.48,1.54,0.71,2.54,0.71c0.24,0,0.64,-0.03,1.04,-0.1c0.27,-0.05,0.53,0.13,0.58,0.41c0.05,0.27,-0.13,0.53,-0.41,0.58c-0.57,0.11,-1.07,0.12,-1.21,0.12ZM14.91,22c-0.04,0,-0.09,-0.01,-0.13,-0.02c-1.59,-0.44,-2.63,-1.03,-3.72,-2.1c-1.4,-1.39,-2.17,-3.24,-2.17,-5.22c0,-1.62,1.38,-2.94,3.08,-2.94c1.7,0,3.08,1.32,3.08,2.94c0,1.07,0.93,1.94,2.08,1.94s2.08,-0.87,2.08,-1.94c0,-3.77,-3.25,-6.83,-7.25,-6.83c-2.84,0,-5.44,1.58,-6.61,4.03c-0.39,0.81,-0.59,1.76,-0.59,2.8c0,0.78,0.07,2.01,0.67,3.61c0.1,0.26,-0.03,0.55,-0.29,0.64c-0.26,0.1,-0.55,-0.04,-0.64,-0.29c-0.49,-1.31,-0.73,-2.61,-0.73,-3.96c0,-1.2,0.23,-2.29,0.68,-3.24c1.33,-2.79,4.28,-4.6,7.51,-4.6c4.55,0,8.25,3.51,8.25,7.83c0,1.62,-1.38,2.94,-3.08,2.94s-3.08,-1.32,-3.08,-2.94c0,-1.07,-0.93,-1.94,-2.08,-1.94s-2.08,0.87,-2.08,1.94c0,1.71,0.66,3.31,1.87,4.51c0.95,0.94,1.86,1.46,3.27,1.85c0.27,0.07,0.42,0.35,0.35,0.61c-0.05,0.23,-0.26,0.38,-0.47,0.38Z").also { _Fingerprint = it }
private var _Folder: ImageVector? = null
val Icons.Filled.Folder: ImageVector
    get() = _Folder ?: vec("Folder", "M10,4H4c-1.1,0,-1.99,0.9,-1.99,2L2,18c0,1.1,0.9,2,2,2h16c1.1,0,2,-0.9,2,-2V8c0,-1.1,-0.9,-2,-2,-2h-8l-2,-2Z").also { _Folder = it }
private var _Forum: ImageVector? = null
val Icons.Filled.Forum: ImageVector
    get() = _Forum ?: vec("Forum", "M21,6h-2v9L6,15v2c0,0.55,0.45,1,1,1h11l4,4L22,7c0,-0.55,-0.45,-1,-1,-1ZM17,12L17,3c0,-0.55,-0.45,-1,-1,-1L3,2c-0.55,0,-1,0.45,-1,1v14l4,-4h10c0.55,0,1,-0.45,1,-1Z").also { _Forum = it }
private var _HomeRepairService: ImageVector? = null
val Icons.Filled.HomeRepairService: ImageVector
    get() = _HomeRepairService ?: vec("HomeRepairService", "M18,16l-2,0l0,-1l-8,0l0,1l-2,0l0,-1l-4,0l0,5l20,0l0,-5l-4,0Z", "M20,8h-3V6c0,-1.1,-0.9,-2,-2,-2H9C7.9,4,7,4.9,7,6v2H4c-1.1,0,-2,0.9,-2,2v4h4v-2h2v2h8v-2h2v2h4v-4C22,8.9,21.1,8,20,8ZM15,8H9V6h6V8Z").also { _HomeRepairService = it }
private var _HourglassTop: ImageVector? = null
val Icons.Filled.HourglassTop: ImageVector
    get() = _HourglassTop ?: vec("HourglassTop", "M6,2l0.01,6L10,12l-3.99,4.01L6,22h12v-6l-4,-4l4,-3.99V2H6ZM16,16.5V20H8v-3.5l4,-4L16,16.5Z").also { _HourglassTop = it }
private var _Lightbulb: ImageVector? = null
val Icons.Filled.Lightbulb: ImageVector
    get() = _Lightbulb ?: vec("Lightbulb", "M9,21c0,0.5,0.4,1,1,1h4c0.6,0,1,-0.5,1,-1v-1L9,20v1ZM12,2C8.1,2,5,5.1,5,9c0,2.4,1.2,4.5,3,5.7L8,17c0,0.5,0.4,1,1,1h6c0.6,0,1,-0.5,1,-1v-2.3c1.8,-1.3,3,-3.4,3,-5.7c0,-3.9,-3.1,-7,-7,-7Z").also { _Lightbulb = it }
private var _LockOpen: ImageVector? = null
val Icons.Filled.LockOpen: ImageVector
    get() = _LockOpen ?: vec("LockOpen", "M12,17c1.1,0,2,-0.9,2,-2s-0.9,-2,-2,-2s-2,0.9,-2,2s0.9,2,2,2ZM18,8h-1L17,6c0,-2.76,-2.24,-5,-5,-5S7,3.24,7,6h1.9c0,-1.71,1.39,-3.1,3.1,-3.1c1.71,0,3.1,1.39,3.1,3.1v2L6,8c-1.1,0,-2,0.9,-2,2v10c0,1.1,0.9,2,2,2h12c1.1,0,2,-0.9,2,-2L20,10c0,-1.1,-0.9,-2,-2,-2ZM18,20L6,20L6,10h12v10Z").also { _LockOpen = it }
private var _ManageAccounts: ImageVector? = null
val Icons.Filled.ManageAccounts: ImageVector
    get() = _ManageAccounts ?: vec("ManageAccounts", "M10,8m-4,0a4,4,0,1,1,8,0a4,4,0,1,1,-8,0", "M10.67,13.02C10.45,13.01,10.23,13,10,13c-2.42,0,-4.68,0.67,-6.61,1.82C2.51,15.34,2,16.32,2,17.35V20h9.26C10.47,18.87,10,17.49,10,16C10,14.93,10.25,13.93,10.67,13.02Z", "M20.75,16c0,-0.22,-0.03,-0.42,-0.06,-0.63l1.14,-1.01l-1,-1.73l-1.45,0.49c-0.32,-0.27,-0.68,-0.48,-1.08,-0.63L18,11h-2l-0.3,1.49c-0.4,0.15,-0.76,0.36,-1.08,0.63l-1.45,-0.49l-1,1.73l1.14,1.01c-0.03,0.21,-0.06,0.41,-0.06,0.63s0.03,0.42,0.06,0.63l-1.14,1.01l1,1.73l1.45,-0.49c0.32,0.27,0.68,0.48,1.08,0.63L16,21h2l0.3,-1.49c0.4,-0.15,0.76,-0.36,1.08,-0.63l1.45,0.49l1,-1.73l-1.14,-1.01C20.72,16.42,20.75,16.22,20.75,16ZM17,18c-1.1,0,-2,-0.9,-2,-2s0.9,-2,2,-2s2,0.9,2,2S18.1,18,17,18Z").also { _ManageAccounts = it }
private var _MiscellaneousServices: ImageVector? = null
val Icons.Filled.MiscellaneousServices: ImageVector
    get() = _MiscellaneousServices ?: vec("MiscellaneousServices", "M14.17,13.71l1.4,-2.42c0.09,-0.15,0.05,-0.34,-0.08,-0.45l-1.48,-1.16c0.03,-0.22,0.05,-0.45,0.05,-0.68s-0.02,-0.46,-0.05,-0.69l1.48,-1.16c0.13,-0.11,0.17,-0.3,0.08,-0.45l-1.4,-2.42c-0.09,-0.15,-0.27,-0.21,-0.43,-0.15L12,4.83c-0.36,-0.28,-0.75,-0.51,-1.18,-0.69l-0.26,-1.85C10.53,2.13,10.38,2,10.21,2h-2.8C7.24,2,7.09,2.13,7.06,2.3L6.8,4.15C6.38,4.33,5.98,4.56,5.62,4.84l-1.74,-0.7c-0.16,-0.06,-0.34,0,-0.43,0.15l-1.4,2.42C1.96,6.86,2,7.05,2.13,7.16l1.48,1.16C3.58,8.54,3.56,8.77,3.56,9s0.02,0.46,0.05,0.69l-1.48,1.16C2,10.96,1.96,11.15,2.05,11.3l1.4,2.42c0.09,0.15,0.27,0.21,0.43,0.15l1.74,-0.7c0.36,0.28,0.75,0.51,1.18,0.69l0.26,1.85C7.09,15.87,7.24,16,7.41,16h2.8c0.17,0,0.32,-0.13,0.35,-0.3l0.26,-1.85c0.42,-0.18,0.82,-0.41,1.18,-0.69l1.74,0.7C13.9,13.92,14.08,13.86,14.17,13.71ZM8.81,11c-1.1,0,-2,-0.9,-2,-2c0,-1.1,0.9,-2,2,-2s2,0.9,2,2C10.81,10.1,9.91,11,8.81,11Z", "M21.92,18.67l-0.96,-0.74c0.02,-0.14,0.04,-0.29,0.04,-0.44c0,-0.15,-0.01,-0.3,-0.04,-0.44l0.95,-0.74c0.08,-0.07,0.11,-0.19,0.05,-0.29l-0.9,-1.55c-0.05,-0.1,-0.17,-0.13,-0.28,-0.1l-1.11,0.45c-0.23,-0.18,-0.48,-0.33,-0.76,-0.44l-0.17,-1.18C18.73,13.08,18.63,13,18.53,13h-1.79c-0.11,0,-0.21,0.08,-0.22,0.19l-0.17,1.18c-0.27,0.12,-0.53,0.26,-0.76,0.44l-1.11,-0.45c-0.1,-0.04,-0.22,0,-0.28,0.1l-0.9,1.55c-0.05,0.1,-0.04,0.22,0.05,0.29l0.95,0.74c-0.02,0.14,-0.03,0.29,-0.03,0.44c0,0.15,0.01,0.3,0.03,0.44l-0.95,0.74c-0.08,0.07,-0.11,0.19,-0.05,0.29l0.9,1.55c0.05,0.1,0.17,0.13,0.28,0.1l1.11,-0.45c0.23,0.18,0.48,0.33,0.76,0.44l0.17,1.18c0.02,0.11,0.11,0.19,0.22,0.19h1.79c0.11,0,0.21,-0.08,0.22,-0.19l0.17,-1.18c0.27,-0.12,0.53,-0.26,0.75,-0.44l1.12,0.45c0.1,0.04,0.22,0,0.28,-0.1l0.9,-1.55C22.03,18.86,22,18.74,21.92,18.67ZM17.63,18.83c-0.74,0,-1.35,-0.6,-1.35,-1.35s0.6,-1.35,1.35,-1.35s1.35,0.6,1.35,1.35S18.37,18.83,17.63,18.83Z").also { _MiscellaneousServices = it }
private var _MusicNote: ImageVector? = null
val Icons.Filled.MusicNote: ImageVector
    get() = _MusicNote ?: vec("MusicNote", "M12,3v10.55c-0.59,-0.34,-1.27,-0.55,-2,-0.55c-2.21,0,-4,1.79,-4,4s1.79,4,4,4s4,-1.79,4,-4V7h4V3h-6Z").also { _MusicNote = it }
private var _MyLocation: ImageVector? = null
val Icons.Filled.MyLocation: ImageVector
    get() = _MyLocation ?: vec("MyLocation", "M12,8c-2.21,0,-4,1.79,-4,4s1.79,4,4,4s4,-1.79,4,-4s-1.79,-4,-4,-4ZM20.94,11c-0.46,-4.17,-3.77,-7.48,-7.94,-7.94L13,1h-2v2.06C6.83,3.52,3.52,6.83,3.06,11L1,11v2h2.06c0.46,4.17,3.77,7.48,7.94,7.94L11,23h2v-2.06c4.17,-0.46,7.48,-3.77,7.94,-7.94L23,13v-2h-2.06ZM12,19c-3.87,0,-7,-3.13,-7,-7s3.13,-7,7,-7s7,3.13,7,7s-3.13,7,-7,7Z").also { _MyLocation = it }
private var _NewReleases: ImageVector? = null
val Icons.Filled.NewReleases: ImageVector
    get() = _NewReleases ?: vec("NewReleases", "M23,12l-2.44,-2.78l0.34,-3.68l-3.61,-0.82l-1.89,-3.18L12,3L8.6,1.54L6.71,4.72l-3.61,0.81l0.34,3.68L1,12l2.44,2.78l-0.34,3.69l3.61,0.82l1.89,3.18L12,21l3.4,1.46l1.89,-3.18l3.61,-0.82l-0.34,-3.68L23,12ZM13,17h-2v-2h2v2ZM13,13h-2L11,7h2v6Z").also { _NewReleases = it }
private var _NotificationsActive: ImageVector? = null
val Icons.Filled.NotificationsActive: ImageVector
    get() = _NotificationsActive ?: vec("NotificationsActive", "M7.58,4.08L6.15,2.65C3.75,4.48,2.17,7.3,2.03,10.5h2c0.15,-2.65,1.51,-4.97,3.55,-6.42ZM19.97,10.5h2c-0.15,-3.2,-1.73,-6.02,-4.12,-7.85l-1.42,1.43c2.02,1.45,3.39,3.77,3.54,6.42ZM18,11c0,-3.07,-1.64,-5.64,-4.5,-6.32L13.5,4c0,-0.83,-0.67,-1.5,-1.5,-1.5s-1.5,0.67,-1.5,1.5v0.68C7.63,5.36,6,7.92,6,11v5l-2,2v1h16v-1l-2,-2v-5ZM12,22c0.14,0,0.27,-0.01,0.4,-0.04c0.65,-0.14,1.18,-0.58,1.44,-1.18c0.1,-0.24,0.15,-0.5,0.15,-0.78h-4c0.01,1.1,0.9,2,2.01,2Z").also { _NotificationsActive = it }
private var _NotificationsOff: ImageVector? = null
val Icons.Filled.NotificationsOff: ImageVector
    get() = _NotificationsOff ?: vec("NotificationsOff", "M20,18.69L7.84,6.14L5.27,3.49L4,4.76l2.8,2.8v0.01c-0.52,0.99,-0.8,2.16,-0.8,3.42v5l-2,2v1h13.73l2,2L21,19.72l-1,-1.03ZM12,22c1.11,0,2,-0.89,2,-2h-4c0,1.11,0.89,2,2,2ZM18,14.68L18,11c0,-3.08,-1.64,-5.64,-4.5,-6.32L13.5,4c0,-0.83,-0.67,-1.5,-1.5,-1.5s-1.5,0.67,-1.5,1.5v0.68c-0.15,0.03,-0.29,0.08,-0.42,0.12c-0.1,0.03,-0.2,0.07,-0.3,0.11h-0.01c-0.01,0,-0.01,0,-0.02,0.01c-0.23,0.09,-0.46,0.2,-0.68,0.31c0,0,-0.01,0,-0.01,0.01L18,14.68Z").also { _NotificationsOff = it }
private var _OpenInBrowser: ImageVector? = null
val Icons.Filled.OpenInBrowser: ImageVector
    get() = _OpenInBrowser ?: vec("OpenInBrowser", "M19,4L5,4c-1.11,0,-2,0.9,-2,2v12c0,1.1,0.89,2,2,2h4v-2L5,18L5,8h14v10h-4v2h4c1.1,0,2,-0.9,2,-2L21,6c0,-1.1,-0.89,-2,-2,-2ZM12,10l-4,4h3v6h2v-6h3l-4,-4Z").also { _OpenInBrowser = it }
private var _Payment: ImageVector? = null
val Icons.Filled.Payment: ImageVector
    get() = _Payment ?: vec("Payment", "M20,4L4,4c-1.11,0,-1.99,0.89,-1.99,2L2,18c0,1.11,0.89,2,2,2h16c1.11,0,2,-0.89,2,-2L22,6c0,-1.11,-0.89,-2,-2,-2ZM20,18L4,18v-6h16v6ZM20,8L4,8L4,6h16v2Z").also { _Payment = it }
private var _PhoneAndroid: ImageVector? = null
val Icons.Filled.PhoneAndroid: ImageVector
    get() = _PhoneAndroid ?: vec("PhoneAndroid", "M16,1L8,1C6.34,1,5,2.34,5,4v16c0,1.66,1.34,3,3,3h8c1.66,0,3,-1.34,3,-3L19,4c0,-1.66,-1.34,-3,-3,-3ZM14,21h-4v-1h4v1ZM17.25,18L6.75,18L6.75,4h10.5v14Z").also { _PhoneAndroid = it }
private var _PictureAsPdf: ImageVector? = null
val Icons.Filled.PictureAsPdf: ImageVector
    get() = _PictureAsPdf ?: vec("PictureAsPdf", "M20,2L8,2c-1.1,0,-2,0.9,-2,2v12c0,1.1,0.9,2,2,2h12c1.1,0,2,-0.9,2,-2L22,4c0,-1.1,-0.9,-2,-2,-2ZM11.5,9.5c0,0.83,-0.67,1.5,-1.5,1.5L9,11v2L7.5,13L7.5,7L10,7c0.83,0,1.5,0.67,1.5,1.5v1ZM16.5,11.5c0,0.83,-0.67,1.5,-1.5,1.5h-2.5L12.5,7L15,7c0.83,0,1.5,0.67,1.5,1.5v3ZM20.5,8.5L19,8.5v1h1.5L20.5,11L19,11v2h-1.5L17.5,7h3v1.5ZM9,9.5h1v-1L9,8.5v1ZM4,6L2,6v14c0,1.1,0.9,2,2,2h14v-2L4,20L4,6ZM14,11.5h1v-3h-1v3Z").also { _PictureAsPdf = it }
private var _Print: ImageVector? = null
val Icons.Filled.Print: ImageVector
    get() = _Print ?: vec("Print", "M19,8L5,8c-1.66,0,-3,1.34,-3,3v6h4v4h12v-4h4v-6c0,-1.66,-1.34,-3,-3,-3ZM16,19L8,19v-5h8v5ZM19,12c-0.55,0,-1,-0.45,-1,-1s0.45,-1,1,-1s1,0.45,1,1s-0.45,1,-1,1ZM18,3L6,3v4h12L18,3Z").also { _Print = it }
private var _QrCode2: ImageVector? = null
val Icons.Filled.QrCode2: ImageVector
    get() = _QrCode2 ?: vec("QrCode2", "M15,21h-2v-2h2V21ZM13,14h-2v5h2V14ZM21,12h-2v4h2V12ZM19,10h-2v2h2V10ZM7,12H5v2h2V12ZM5,10H3v2h2V10ZM12,5h2V3h-2V5ZM4.5,4.5v3h3v-3H4.5ZM9,9H3V3h6V9ZM4.5,16.5v3h3v-3H4.5ZM9,21H3v-6h6V21ZM16.5,4.5v3h3v-3H16.5ZM21,9h-6V3h6V9ZM19,19v-3l-4,0v2h2v3h4v-2H19ZM17,12l-4,0v2h4V12ZM13,10H7v2h2v2h2v-2h2V10ZM14,9V7h-2V5h-2v4L14,9ZM6.75,5.25h-1.5v1.5h1.5V5.25ZM6.75,17.25h-1.5v1.5h1.5V17.25ZM18.75,5.25h-1.5v1.5h1.5V5.25Z").also { _QrCode2 = it }
private var _ReceiptLong: ImageVector? = null
val Icons.Filled.ReceiptLong: ImageVector
    get() = _ReceiptLong ?: vec("ReceiptLong", "M19.5,3.5L18,2l-1.5,1.5L15,2l-1.5,1.5L12,2l-1.5,1.5L9,2L7.5,3.5L6,2v14H3v3c0,1.66,1.34,3,3,3h12c1.66,0,3,-1.34,3,-3V2L19.5,3.5ZM19,19c0,0.55,-0.45,1,-1,1s-1,-0.45,-1,-1v-3H8V5h11V19Z", "M9,7h6v2h-6Z", "M16,7h2v2h-2Z", "M9,10h6v2h-6Z", "M16,10h2v2h-2Z").also { _ReceiptLong = it }
private var _RestartAlt: ImageVector? = null
val Icons.Filled.RestartAlt: ImageVector
    get() = _RestartAlt ?: vec("RestartAlt", "M12,5V2L8,6l4,4V7c3.31,0,6,2.69,6,6c0,2.97,-2.17,5.43,-5,5.91v2.02c3.95,-0.49,7,-3.85,7,-7.93C20,8.58,16.42,5,12,5Z", "M6,13c0,-1.65,0.67,-3.15,1.76,-4.24L6.34,7.34C4.9,8.79,4,10.79,4,13c0,4.08,3.05,7.44,7,7.93v-2.02C8.17,18.43,6,15.97,6,13Z").also { _RestartAlt = it }
private var _RestoreFromTrash: ImageVector? = null
val Icons.Filled.RestoreFromTrash: ImageVector
    get() = _RestoreFromTrash ?: vec("RestoreFromTrash", "M19,4h-3.5l-1,-1h-5l-1,1L5,4v2h14ZM6,7v12c0,1.1,0.9,2,2,2h8c1.1,0,2,-0.9,2,-2L18,7L6,7ZM14,14v4h-4v-4L8,14l4,-4l4,4h-2Z").also { _RestoreFromTrash = it }
private var _Save: ImageVector? = null
val Icons.Filled.Save: ImageVector
    get() = _Save ?: vec("Save", "M17,3L5,3c-1.11,0,-2,0.9,-2,2v14c0,1.1,0.89,2,2,2h14c1.1,0,2,-0.9,2,-2L21,7l-4,-4ZM12,19c-1.66,0,-3,-1.34,-3,-3s1.34,-3,3,-3s3,1.34,3,3s-1.34,3,-3,3ZM15,9L5,9L5,5h10v4Z").also { _Save = it }
private var _Schedule: ImageVector? = null
val Icons.Filled.Schedule: ImageVector
    get() = _Schedule ?: vec("Schedule", "M11.99,2C6.47,2,2,6.48,2,12s4.47,10,9.99,10C17.52,22,22,17.52,22,12S17.52,2,11.99,2ZM12,20c-4.42,0,-8,-3.58,-8,-8s3.58,-8,8,-8s8,3.58,8,8s-3.58,8,-8,8Z", "M12.5,7H11v6l5.25,3.15l0.75,-1.23l-4.5,-2.67Z").also { _Schedule = it }
private var _Security: ImageVector? = null
val Icons.Filled.Security: ImageVector
    get() = _Security ?: vec("Security", "M12,1L3,5v6c0,5.55,3.84,10.74,9,12c5.16,-1.26,9,-6.45,9,-12L21,5l-9,-4ZM12,11.99h7c-0.53,4.12,-3.28,7.79,-7,8.94L12,12L5,12L5,6.3l7,-3.11v8.8Z").also { _Security = it }
private var _Shield: ImageVector? = null
val Icons.Filled.Shield: ImageVector
    get() = _Shield ?: vec("Shield", "M12,1L3,5v6c0,5.55,3.84,10.74,9,12c5.16,-1.26,9,-6.45,9,-12V5l-9,-4Z").also { _Shield = it }
private var _Sms: ImageVector? = null
val Icons.Filled.Sms: ImageVector
    get() = _Sms ?: vec("Sms", "M20,2L4,2c-1.1,0,-1.99,0.9,-1.99,2L2,22l4,-4h14c1.1,0,2,-0.9,2,-2L22,4c0,-1.1,-0.9,-2,-2,-2ZM9,11L7,11L7,9h2v2ZM13,11h-2L11,9h2v2ZM17,11h-2L15,9h2v2Z").also { _Sms = it }
private var _SupportAgent: ImageVector? = null
val Icons.Filled.SupportAgent: ImageVector
    get() = _SupportAgent ?: vec("SupportAgent", "M21,12.22C21,6.73,16.74,3,12,3c-4.69,0,-9,3.65,-9,9.28C2.4,12.62,2,13.26,2,14v2c0,1.1,0.9,2,2,2h1v-6.1c0,-3.87,3.13,-7,7,-7s7,3.13,7,7V19h-8v2h8c1.1,0,2,-0.9,2,-2v-1.22c0.59,-0.31,1,-0.92,1,-1.64v-2.3C22,13.14,21.59,12.53,21,12.22Z", "M9,13m-1,0a1,1,0,1,1,2,0a1,1,0,1,1,-2,0", "M15,13m-1,0a1,1,0,1,1,2,0a1,1,0,1,1,-2,0", "M18,11.03C17.52,8.18,15.04,6,12.05,6c-3.03,0,-6.29,2.51,-6.03,6.45c2.47,-1.01,4.33,-3.21,4.86,-5.89C12.19,9.19,14.88,11,18,11.03Z").also { _SupportAgent = it }
private var _SwapHoriz: ImageVector? = null
val Icons.Filled.SwapHoriz: ImageVector
    get() = _SwapHoriz ?: vec("SwapHoriz", "M6.99,11L3,15l3.99,4v-3H14v-2H6.99v-3ZM21,9l-3.99,-4v3H10v2h7.01v3L21,9Z").also { _SwapHoriz = it }
private var _SystemUpdate: ImageVector? = null
val Icons.Filled.SystemUpdate: ImageVector
    get() = _SystemUpdate ?: vec("SystemUpdate", "M17,1.01L7,1c-1.1,0,-2,0.9,-2,2v18c0,1.1,0.9,2,2,2h10c1.1,0,2,-0.9,2,-2L19,3c0,-1.1,-0.9,-1.99,-2,-1.99ZM17,19L7,19L7,5h10v14ZM16,13h-3L13,8h-2v5L8,13l4,4l4,-4Z").also { _SystemUpdate = it }
private var _TableView: ImageVector? = null
val Icons.Filled.TableView: ImageVector
    get() = _TableView ?: vec("TableView", "M19,7H9C7.9,7,7,7.9,7,9v10c0,1.1,0.9,2,2,2h10c1.1,0,2,-0.9,2,-2V9C21,7.9,20.1,7,19,7ZM19,9v2H9V9H19ZM13,15v-2h2v2H13ZM15,17v2h-2v-2H15ZM11,15H9v-2h2V15ZM17,13h2v2h-2V13ZM9,17h2v2H9V17ZM17,19v-2h2v2H17ZM6,17H5c-1.1,0,-2,-0.9,-2,-2V5c0,-1.1,0.9,-2,2,-2h10c1.1,0,2,0.9,2,2v1h-2V5H5v10h1V17Z").also { _TableView = it }
private var _TrackChanges: ImageVector? = null
val Icons.Filled.TrackChanges: ImageVector
    get() = _TrackChanges ?: vec("TrackChanges", "M19.07,4.93l-1.41,1.41C19.1,7.79,20,9.79,20,12c0,4.42,-3.58,8,-8,8s-8,-3.58,-8,-8c0,-4.08,3.05,-7.44,7,-7.93v2.02C8.16,6.57,6,9.03,6,12c0,3.31,2.69,6,6,6s6,-2.69,6,-6c0,-1.66,-0.67,-3.16,-1.76,-4.24l-1.41,1.41C15.55,9.9,16,10.9,16,12c0,2.21,-1.79,4,-4,4s-4,-1.79,-4,-4c0,-1.86,1.28,-3.41,3,-3.86v2.14c-0.6,0.35,-1,0.98,-1,1.72c0,1.1,0.9,2,2,2s2,-0.9,2,-2c0,-0.74,-0.4,-1.38,-1,-1.72V2h-1C6.48,2,2,6.48,2,12s4.48,10,10,10s10,-4.48,10,-10c0,-2.76,-1.12,-5.26,-2.93,-7.07Z").also { _TrackChanges = it }
private var _VerifiedUser: ImageVector? = null
val Icons.Filled.VerifiedUser: ImageVector
    get() = _VerifiedUser ?: vec("VerifiedUser", "M12,1L3,5v6c0,5.55,3.84,10.74,9,12c5.16,-1.26,9,-6.45,9,-12L21,5l-9,-4ZM10,17l-4,-4l1.41,-1.41L10,14.17l6.59,-6.59L18,9l-8,8Z").also { _VerifiedUser = it }
private var _ViewAgenda: ImageVector? = null
val Icons.Filled.ViewAgenda: ImageVector
    get() = _ViewAgenda ?: vec("ViewAgenda", "M19,13H5c-1.1,0,-2,0.9,-2,2v4c0,1.1,0.9,2,2,2h14c1.1,0,2,-0.9,2,-2v-4C21,13.9,20.1,13,19,13Z", "M19,3H5C3.9,3,3,3.9,3,5v4c0,1.1,0.9,2,2,2h14c1.1,0,2,-0.9,2,-2V5C21,3.9,20.1,3,19,3Z").also { _ViewAgenda = it }
private var _Visibility: ImageVector? = null
val Icons.Filled.Visibility: ImageVector
    get() = _Visibility ?: vec("Visibility", "M12,4.5C7,4.5,2.73,7.61,1,12c1.73,4.39,6,7.5,11,7.5s9.27,-3.11,11,-7.5c-1.73,-4.39,-6,-7.5,-11,-7.5ZM12,17c-2.76,0,-5,-2.24,-5,-5s2.24,-5,5,-5s5,2.24,5,5s-2.24,5,-5,5ZM12,9c-1.66,0,-3,1.34,-3,3s1.34,3,3,3s3,-1.34,3,-3s-1.34,-3,-3,-3Z").also { _Visibility = it }
private var _WorkOutline: ImageVector? = null
val Icons.Filled.WorkOutline: ImageVector
    get() = _WorkOutline ?: vec("WorkOutline", "M14,6L14,4h-4v2h4ZM4,8v11h16L20,8L4,8ZM20,6c1.11,0,2,0.89,2,2v11c0,1.11,-0.89,2,-2,2L4,21c-1.11,0,-2,-0.89,-2,-2l0.01,-11c0,-1.11,0.88,-2,1.99,-2h4L8,4c0,-1.11,0.89,-2,2,-2h4c1.11,0,2,0.89,2,2v2h4Z", evenOdd = true).also { _WorkOutline = it }
private var _Workspaces: ImageVector? = null
val Icons.Filled.Workspaces: ImageVector
    get() = _Workspaces ?: vec("Workspaces", "M6,13c-2.2,0,-4,1.8,-4,4s1.8,4,4,4s4,-1.8,4,-4S8.2,13,6,13ZM12,3C9.8,3,8,4.8,8,7s1.8,4,4,4s4,-1.8,4,-4S14.2,3,12,3ZM18,13c-2.2,0,-4,1.8,-4,4s1.8,4,4,4s4,-1.8,4,-4S20.2,13,18,13Z").also { _Workspaces = it }
