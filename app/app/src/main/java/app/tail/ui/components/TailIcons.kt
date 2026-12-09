package app.tail.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Icons exported 1:1 from the Figma file (2px round strokes). Tint them with `Icon(tint = ...)`. */
object TailIcons {
    private fun stroked(name: String, size: Float, vararg paths: String): ImageVector =
        ImageVector.Builder(name, size.dp, size.dp, size, size).apply {
            for (d in paths) addPath(
                pathData = addPathNodes(d), stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()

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
        "M13.73 21C13.5542 21.3031 13.3019 21.5547 12.9982 21.7295C12.6946 21.9044 12.3504 21.9965 12 21.9965C11.6496 21.9965 11.3054 21.9044 11.0018 21.7295C10.6982 21.5547 10.4458 21.3031 10.27 21",
    )

    val Wallet = stroked(
        "Wallet", 24f,
        "M19 7V5C19 4.46957 18.7893 3.96086 18.4142 3.58579C18.0391 3.21071 17.5304 3 17 3H5C4.46957 3 3.96086 3.21071 3.58579 3.58579C3.21071 3.96086 3 4.46957 3 5V19C3 19.5304 3.21071 20.0391 3.58579 20.4142C3.96086 20.7893 4.46957 21 5 21H19C19.5304 21 20.0391 20.7893 20.4142 20.4142C20.7893 20.0391 21 19.5304 21 19V17",
        "M21 12H16C15.4696 12 14.9609 12.2107 14.5858 12.5858C14.2107 12.9609 14 13.4696 14 14C14 14.5304 14.2107 15.0391 14.5858 15.4142C14.9609 15.7893 15.4696 16 16 16H21V12Z",
    )

    val Bank = stroked(
        "Bank", 24f,
        "M3 21H21", "M5 21V10", "M9 21V10", "M15 21V10", "M19 21V10", "M12 3L3 9H21L12 3Z",
    )

    val Bolt = stroked("Bolt", 24f, "M13 2L4 14H11L10 22L19 10H12L13 2Z")

    /** QR viewfinder: four rounded corners and a scan line, drawn on a 120 x 120 grid. */
    val Viewfinder = stroked(
        "Viewfinder", 120f,
        "M15 35V25C15 22.3478 16.0536 19.8043 17.9289 17.9289C19.8043 16.0536 22.3478 15 25 15H35",
        "M85 15H95C97.6522 15 100.196 16.0536 102.071 17.9289C103.946 19.8043 105 22.3478 105 25V35",
        "M105 85V95C105 97.6522 103.946 100.196 102.071 102.071C100.196 103.946 97.6522 105 95 105H85",
        "M35 105H25C22.3478 105 19.8043 103.946 17.9289 102.071C16.0536 100.196 15 97.6522 15 95V85",
        "M35 60H85",
    )
}
