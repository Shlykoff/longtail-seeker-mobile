package app.tail.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The icon components (Icon/...) of the Figma file, exported 1:1 (24 x 24 grid, 2px round strokes).
 * Tint them with `Icon(tint = ...)`.
 */
object TailIcons {
    private fun stroked(name: String, size: Float, vararg paths: String): ImageVector =
        ImageVector.Builder(name, size.dp, size.dp, size, size).apply {
            for (d in paths) addPath(
                pathData = addPathNodes(d), stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()

    private const val CIRCLE = "M21 12C21 16.9706 16.9706 21 12 21C7.02944 21 3 16.9706 3 12C3 7.02944 7.02944 3 12 3C16.9706 3 21 7.02944 21 12Z"
    private const val SHIELD = "M12 3L20 6V12C20 17 16.5 20 12 21C7.5 20 4 17 4 12V6L12 3Z"

    val Scan = stroked(
        "Scan", 24f,
        "M3 7V5C3 4.46957 3.21071 3.96086 3.58579 3.58579C3.96086 3.21071 4.46957 3 5 3H7",
        "M17 3H19C19.5304 3 20.0391 3.21071 20.4142 3.58579C20.7893 3.96086 21 4.46957 21 5V7",
        "M21 17V19C21 19.5304 20.7893 20.0391 20.4142 20.4142C20.0391 20.7893 19.5304 21 19 21H17",
        "M7 21H5C4.46957 21 3.96086 20.7893 3.58579 20.4142C3.21071 20.0391 3 19.5304 3 19V17",
        "M7 12H17",
    )

    val Bell = stroked(
        "Bell", 24f,
        "M18 8C18 6.4087 17.3679 4.88258 16.2426 3.75736C15.1174 2.63214 13.5913 2 12 2C10.4087 2 8.88258 2.63214 7.75736 3.75736C6.63214 4.88258 6 6.4087 6 8C6 15 3 17 3 17H21C21 17 18 15 18 8Z",
        "M13.73 21C13.5542 21.3031 13.3018 21.5547 12.9982 21.7295C12.6946 21.9044 12.3504 21.9965 12 21.9965C11.6496 21.9965 11.3054 21.9044 11.0018 21.7295C10.6982 21.5547 10.4458 21.3031 10.27 21",
    )

    val Wallet = stroked(
        "Wallet", 24f,
        "M19 7V5C19 4.46957 18.7893 3.96086 18.4142 3.58579C18.0391 3.21071 17.5304 3 17 3H5C4.46957 3 3.96086 3.21071 3.58579 3.58579C3.21071 3.96086 3 4.46957 3 5V19C3 19.5304 3.21071 20.0391 3.58579 20.4142C3.96086 20.7893 4.46957 21 5 21H19C19.5304 21 20.0391 20.7893 20.4142 20.4142C20.7893 20.0391 21 19.5304 21 19V17",
        "M21 12H16C15.4696 12 14.9609 12.2107 14.5858 12.5858C14.2107 12.9609 14 13.4696 14 14C14 14.5304 14.2107 15.0391 14.5858 15.4142C14.9609 15.7893 15.4696 16 16 16H21V12Z",
    )

    val Landmark = stroked("Landmark", 24f, "M3 21H21", "M5 21V10", "M9 21V10", "M15 21V10", "M19 21V10", "M12 3L3 9H21L12 3Z")

    val TrendingUp = stroked("TrendingUp", 24f, "M3 17L9 11L13 15L21 7", "M15 7H21V13")
    val TrendingDown = stroked("TrendingDown", 24f, "M3 7L9 13L13 9L21 17", "M15 17H21V11")

    val Shield = stroked("Shield", 24f, SHIELD)
    val ShieldCheck = stroked("ShieldCheck", 24f, SHIELD, "M9 12L11 14L15 10")
    val ShieldAlert = stroked("ShieldAlert", 24f, SHIELD, "M12 8V12", "M12 16H12.01")

    val CheckCircle = stroked("CheckCircle", 24f, CIRCLE, "M8 12L11 15L16 9")
    val AlertTriangle = stroked("AlertTriangle", 24f, "M12 3L22 21H2L12 3Z", "M12 10V15", "M12 18H12.01")
    val XCircle = stroked("XCircle", 24f, CIRCLE, "M9 9L15 15", "M15 9L9 15")
    val HelpCircle = stroked(
        "HelpCircle", 24f, CIRCLE,
        "M9.5 9.49999C9.50157 9.04964 9.62476 8.60808 9.85656 8.22196C10.0884 7.83584 10.4202 7.5195 10.8169 7.30638C11.2136 7.09325 11.6606 6.99125 12.1105 7.01116C12.5604 7.03106 12.9966 7.17212 13.3729 7.41945C13.7493 7.66677 14.0519 8.01117 14.2487 8.41625C14.4455 8.82133 14.5292 9.27205 14.491 9.72078C14.4528 10.1695 14.2941 10.5996 14.0316 10.9656C13.7692 11.3316 13.4128 11.6199 13 11.8C12.3 12.2 12 12.7 12 13.5",
        "M12 17H12.01",
    )
    val Info = stroked("Info", 24f, CIRCLE, "M12 11V16", "M12 8H12.01")

    val X = stroked("X", 24f, "M6 6L18 18", "M18 6L6 18")
    val Plus = stroked("Plus", 24f, "M12 5V19", "M5 12H19")
    val Search = stroked("Search", 24f, "M18 11C18 14.866 14.866 18 11 18C7.13401 18 4 14.866 4 11C4 7.13401 7.13401 4 11 4C14.866 4 18 7.13401 18 11Z", "M21 21L16.7 16.7")

    val ChevronLeft = stroked("ChevronLeft", 24f, "M15 6L9 12L15 18")
    val ChevronRight = stroked("ChevronRight", 24f, "M9 6L15 12L9 18")
    val ChevronDown = stroked("ChevronDown", 24f, "M6 9L12 15L18 9")

    val Copy = stroked(
        "Copy", 24f,
        "M11 9H19C20.1046 9 21 9.89543 21 11V19C21 20.1046 20.1046 21 19 21H11C9.89543 21 9 20.1046 9 19V11C9 9.89543 9.89543 9 11 9Z",
        "M5 15H4C3.73478 15 3.48043 14.8946 3.29289 14.7071C3.10536 14.5196 3 14.2652 3 14V4C3 3.73478 3.10536 3.48043 3.29289 3.29289C3.48043 3.10536 3.73478 3 4 3H14C14.2652 3 14.5196 3.10536 14.7071 3.29289C14.8946 3.48043 15 3.73478 15 4V5",
    )

    val Zap = stroked("Zap", 24f, "M13 2L4 14H11L10 22L19 10H12L13 2Z")
    val Swap = stroked("Swap", 24f, "M7 4V18", "M3 14L7 18L11 14", "M17 20V6", "M13 10L17 6L21 10")
    val Droplet = stroked(
        "Droplet", 24f,
        "M12 3C16 8 18 11 18 14C18 15.5913 17.3679 17.1174 16.2426 18.2426C15.1174 19.3679 13.5913 20 12 20C10.4087 20 8.88258 19.3679 7.75736 18.2426C6.63214 17.1174 6 15.5913 6 14C6 11 8 8 12 3Z",
    )
    val Users = stroked(
        "Users", 24f,
        "M17 21V19C17 17.9391 16.5786 16.9217 15.8284 16.1716C15.0783 15.4214 14.0609 15 13 15H7C5.93913 15 4.92172 15.4214 4.17157 16.1716C3.42143 16.9217 3 17.9391 3 19V21",
        "M14 7C14 9.20914 12.2091 11 10 11C7.79086 11 6 9.20914 6 7C6 4.79086 7.79086 3 10 3C12.2091 3 14 4.79086 14 7Z",
        "M21 21V19C20.9993 18.1137 20.7044 17.2528 20.1614 16.5523C19.6184 15.8519 18.8581 15.3516 18 15.13",
        "M16 3.13C16.8604 3.35031 17.623 3.85071 18.1676 4.55232C18.7122 5.25392 19.0078 6.11683 19.0078 7.005C19.0078 7.89318 18.7122 8.75608 18.1676 9.45769C17.623 10.1593 16.8604 10.6597 16 10.88",
    )
    val Clock = stroked("Clock", 24f, CIRCLE, "M12 7V12L15 14")
    val Trash = stroked("Trash", 24f, "M3 6H21", "M8 6V4H16V6", "M6 6L7 20H17L18 6")
    val ExternalLink = stroked(
        "ExternalLink", 24f, "M14 4H20V10", "M20 4L11 13",
        "M18 14V19C18 19.2652 17.8946 19.5196 17.7071 19.7071C17.5196 19.8946 17.2652 20 17 20H5C4.73478 20 4.48043 19.8946 4.29289 19.7071C4.10536 19.5196 4 19.2652 4 19V7C4 6.73478 4.10536 6.48043 4.29289 6.29289C4.48043 6.10536 4.73478 6 5 6H10",
    )
    val LogOut = stroked(
        "LogOut", 24f,
        "M9 21H5C4.46957 21 3.96086 20.7893 3.58579 20.4142C3.21071 20.0391 3 19.5304 3 19V5C3 4.46957 3.21071 3.96086 3.58579 3.58579C3.96086 3.21071 4.46957 3 5 3H9",
        "M16 17L21 12L16 7", "M21 12H9",
    )

    /** The "scan" icon at 120 x 120 with the same 2px stroke as the 24 px one: four corners and a scan line. */
    val Viewfinder = stroked(
        "Viewfinder", 120f,
        "M15 35V25C15 22.3478 16.0536 19.8043 17.9289 17.9289C19.8043 16.0536 22.3478 15 25 15H35",
        "M85 15H95C97.6522 15 100.196 16.0536 102.071 17.9289C103.946 19.8043 105 22.3478 105 25V35",
        "M105 85V95C105 97.6522 103.946 100.196 102.071 102.071C100.196 103.946 97.6522 105 95 105H85",
        "M35 105H25C22.3478 105 19.8043 103.946 17.9289 102.071C16.0536 100.196 15 97.6522 15 95V85",
        "M35 60H85",
    )
}
