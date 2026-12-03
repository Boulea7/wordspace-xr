package io.github.boulea7.wordspace.platform

import android.app.Activity
import android.app.Application
import android.os.Bundle
import io.github.boulea7.wordspace.data.AppContainer
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.wordSpaceApp
import com.pico.spatial.ui.foundation.dsl.launch

/**
 * WordSpace 应用入口：创建唯一 [AppContainer]（文件仓库 + 内置词库种子 + 调度引擎 + TTS），
 * 注入进程级 [StudyController.shared]，然后构建 Spatial 窗口图
 * （主 DefaultWindowContainer + 统计看板 WindowContainer）。
 *
 * 不持有任何 Activity 引用；onStop 时强制落盘一次（SPEC 10.8 节点）。
 */
class WordSpaceApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        StudyController.shared.attach(container)

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {
                // 会话/设置变更的异步保存通常已排队；这里再同步落盘最新内存态。
                StudyController.shared.flushToDisk()
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })

        launch(::wordSpaceApp)
    }
}
