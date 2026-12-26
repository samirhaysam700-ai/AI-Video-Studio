package com.samir.aivideostudio.ui.navigation

enum class StudioRoute(val route: String, val arabicTitle: String) {
    HOME("home", "الصفحة الرئيسية"),
    EDITOR("editor", "استوديو المونتاج"),
    NEW_PROJECT("new_project", "مشروع جديد"),
    VIDEO_PICKER("video_picker", "اختيار الفيديو"),
    REFERENCE_VIDEO("reference_video", "فيديو مرجعي"),
    AUTO_EDIT("auto_edit", "المونتاج التلقائي"),
    TRANSCRIPTION("transcription", "التفريغ الصوتي"),
    VOICEOVER("voiceover", "التعليق الصوتي"),
    CAPTION_EDITOR("caption_editor", "تعديل الكابشن"),
    EFFECTS("effects", "المؤثرات"),
    MOTION_GRAPHICS("motion_graphics", "الموشن جرافيك"),
    PREVIEW("preview", "معاينة الفيديو"),
    EXPORT("export", "التصدير"),
    MY_PROJECTS("my_projects", "مشاريعي"),
    SETTINGS("settings", "الإعدادات")
}
