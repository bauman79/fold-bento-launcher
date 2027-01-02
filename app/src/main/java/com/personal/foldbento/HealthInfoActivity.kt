package com.personal.foldbento

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle

/** Health Connect shows this when the user asks why the launcher wants the step count. Without it the permission is refused. */
class HealthInfoActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AlertDialog.Builder(this)
            .setTitle("걸음 수를 쓰는 곳")
            .setMessage(
                "\"오늘 얼마나 걸었어?\"라고 물었을 때만 오늘 걸음 수를 읽습니다.\n\n" +
                    "온라인 AI와 대화하는 중이면 그 숫자가 답을 만들기 위해 AI 서비스로 전달됩니다. 다른 건강 기록은 읽지 않습니다."
            )
            .setPositiveButton("확인", null)
            .setOnDismissListener { finish() }
            .show()
    }
}
