package vn.notplayer.app

import android.app.Application
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Library.init(this)
        NewPipe.init(YtDownloader.instance, Localization("vi", "VN"), ContentCountry("VN"))
    }
}
