package cn.traveljournal.app.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf

/** 应用语言。值会存进 SharedPreferences，默认简体中文。 */
enum class AppLanguage(val code: String) {
    ZH("zh"),
    EN("en");

    companion object {
        fun from(code: String?): AppLanguage = if (code == EN.code) EN else ZH
    }
}

/**
 * 全局语言状态：Compose 侧通过 [LocalStrings] 取文案；
 * 数据层（WebDAV 报错、备份异常等）用 [tr] 取当前语言的一句话提示。
 */
object LangRuntime {
    @Volatile
    var current: AppLanguage = AppLanguage.ZH

    val s: Strings
        get() = stringsFor(current)
}

/** 按语言取文案表 */
fun stringsFor(lang: AppLanguage): Strings =
    if (lang == AppLanguage.EN) EnStrings else ZhStrings

/** 数据层双语助手：zh 为简体中文，en 为英文 */
fun tr(zh: String, en: String): String = if (LangRuntime.current == AppLanguage.EN) en else zh

/**
 * 全部界面文案。用接口而不是 XML 资源，是为了切换语言时只需重组、不必重建 Activity，
 * 也避免 XML 里转义引号和百分号带来的坑。
 */
interface Strings {
    // 通用
    val back: String
    val cancel: String
    val confirm: String
    val save: String
    val delete: String

    // 标签栏
    val tabTrips: String
    val tabMap: String
    val tabMe: String

    // 行程列表
    val listEmptySubtitle: String
    fun listSummary(count: Int, km: String): String
    val shareCard: String
    val shareChooser: String
    val shareFailed: String
    val cloudSync: String
    fun synced(count: Int): String
    fun syncFailed(msg: String): String
    val emptyTitle: String
    val emptyBody: String
    val addTrip: String
    val flightWord: String
    val trainWord: String
    val searchTripsHint: String
    val searchEmpty: String
    fun monthTrips(count: Int): String
    val deleteTripTitle: String
    fun deleteTripBody(route: String): String

    // 检票与集票箱
    val filterAll: String
    val filterUpcoming: String
    val filterBox: String
    val tearTicket: String
    val ticketPending: String
    val ticketBoxTitle: String
    fun ticketBoxSubtitle(count: Int): String
    val ticketBoxEmptyTitle: String
    val ticketBoxEmptyBody: String
    fun boxCountLabel(count: Int): String
    val noUpcomingTitle: String
    val noUpcomingBody: String
    val tearHint: String
    val tearHintMore: String
    val tearHintRelease: String
    val tornTitle: String
    fun tornBody(route: String): String
    val openTicketBox: String
    val doneWord: String
    val stubLabel: String
    val passLabelFlight: String
    val passLabelTrain: String
    fun tornAtLabel(day: String): String
    val takeBack: String
    fun takeBackBody(route: String): String
    val tookBack: String

    // 新增 / 编辑行程
    val newTrip: String
    val editTrip: String
    val recordJourney: String
    val editJourney: String
    val lookupHint: String
    // 图片识别乘坐信息
    val recognizeTitle: String
    val recognizeSubtitle: String
    val recognizeBusy: String
    val recognizeFailed: String
    val recognizePrivacy: String
    fun recognizeDone(number: String): String
    val trainTag: String
    val flightTag: String
    val flightNo: String
    val trainNo: String
    val flightNoHint: String
    val trainNoHint: String
    val lookupFlight: String
    val lookupStops: String
    val notFoundTrain: String
    val notFound: String
    fun lookupFailed(msg: String): String
    fun recognized(from: String, to: String): String
    val dateLabel: String
    val fromAirport: String
    val fromStation: String
    val toAirport: String
    val toStation: String
    val noteLabel: String
    val noteHint: String
    val formTip: String
    val departTimeLabel: String
    val arriveTimeLabel: String
    val timeHint: String
    val timePick: String
    val nextDay: String
    fun routeApprox(from: String, to: String): String
    val photosTitle: String
    val photosSubtitle: String
    val addPhoto: String
    val photosLocalOnly: String
    fun photoCount(count: Int): String
    val photoView: String
    fun stopPickerTitle(no: String): String
    fun stopPickerHint(count: Int): String
    val boardHere: String
    val alightHere: String
    fun arriveAt(time: String): String
    fun departAt(time: String): String
    val searchPlacesHint: String

    // 总览
    val overviewTitle: String
    fun overviewSubtitle(cities: Int, km: String): String
    val flights: String
    val trains: String
    val citiesLabel: String
    val distanceLabel: String
    val mapEmpty: String

    // 我的
    val meTitle: String
    val meSubtitle: String
    val appName: String
    val mitLicense: String
    val hasUpdate: String
    val updates: String
    val checkingUpdate: String
    val networkUnavailable: String
    fun updateReady(current: String, latest: String): String
    fun upToDate(version: String): String
    fun notChecked(version: String): String
    val viewUpdate: String
    val checkUpdate: String
    val developerRole: String
    val designRole: String
    val authorsTitle: String
    val openProfile: String
    val repoTitle: String
    val feedbackTitle: String
    val feedbackSubtitle: String
    val webdavBackup: String
    fun lastBackupAt(time: String): String
    val davProviders: String
    val termsTitle: String
    val termsSubtitle: String
    val licenseTitle: String
    val changelogTitle: String
    val changelogSubtitle: String
    val copyright: String
    val language: String
    val languageSubtitle: String
    val languageTitle: String
    val languageZh: String
    val languageEn: String
    val newVersionTitle: String
    val whatsNew: String
    val downloadUpdate: String
    val viewRelease: String
    val remindLater: String
    val defaultReleaseNotes: String

    // 备份
    val backupPageTitle: String
    val davTitle: String
    val davSubtitle: String
    val serverSection: String
    val serverUrl: String
    val account: String
    val emailHint: String
    val password: String
    val appPasswordHint: String
    val remoteFolder: String
    val testConnection: String
    val needFields: String
    val connectFailed: String
    val configSaved: String
    val saveConfigFirst: String
    fun backedUp(count: Int, name: String): String
    val backupFailed: String
    val readFailed: String
    fun restoreDone(count: Int): String
    val restoreFailed: String
    val dataBackup: String
    fun lastTime(time: String): String
    val notBackedUp: String
    val backupNow: String
    val restoreFromCloud: String
    fun latestFile(name: String): String
    val autoDaily: String
    val autoDailySubtitle: String
    val setupGuide: String
    val setupGuideBody: String
    val restorePickTitle: String
    val restoreMergeHint: String
    val noBackups: String

    // 用户协议
    val agreementTitle: String
    val agreementDate: String
    val agreementIntro: String
    val agreementFooter: String
    val agree: String
    val disagree: String
    val agreementClauses: List<Pair<String, String>>

    // 分享卡片
    val shareTitle: String
    fun shareSummary(count: Int, flights: Int, trains: Int, km: String): String
    fun shareCounts(count: Int, flights: Int, trains: Int): String
    val shareFooter: String
    val shareSheetTitle: String
    val shareStyleLabel: String
    val shareStyleHint: String
    val styleOcean: String
    val styleMidnight: String
    val stylePaper: String
    val styleSunset: String
    val shareAction: String
    val generating: String
    val photoBackupNote: String

    // 性能自检与画质档位
    val perfTitle: String
    val perfSubtitle: String
    val perfReady: String
    val perfRunning: String
    val perfRunningHint: String
    val perfIntroBody: String
    val perfStart: String
    val perfSkip: String
    fun perfStats(p95: Int, jank: Int): String
    val perfDeviceLabel: String
    val perfChoose: String
    val perfRich: String
    val perfRichDesc: String
    val perfBalanced: String
    val perfBalancedDesc: String
    val perfSmooth: String
    val perfSmoothDesc: String
    val perfRecommended: String
    val perfConfirm: String
    val perfChangeLater: String
    val perfSettingTitle: String
    fun perfSettingSubtitle(name: String): String
    val perfRerun: String
}

object ZhStrings : Strings {
    override val back = "返回"
    override val cancel = "取消"
    override val confirm = "确定"
    override val save = "保存"
    override val delete = "删除"

    override val tabTrips = "我的行程"
    override val tabMap = "足迹总览"
    override val tabMe = "我的"

    override val listEmptySubtitle = "记录你的每一次出发"
    override fun listSummary(count: Int, km: String) = "共 $count 段 · 约 $km 公里"
    override val shareCard = "分享卡片"
    override val shareChooser = "分享我的足迹"
    override val shareFailed = "生成分享卡片失败"
    override val cloudSync = "云同步"
    override fun synced(count: Int) = "已同步 $count 条行程"
    override fun syncFailed(msg: String) = "同步失败：$msg"
    override val emptyTitle = "还没有行程"
    override val emptyBody = "点右下角 + 记录第一趟旅程\n输入航班号或车次可自动识别路线"
    override val addTrip = "添加行程"
    override val flightWord = "航班"
    override val trainWord = "车次"
    override val searchTripsHint = "搜索站名、航班号或车次"
    override val searchEmpty = "没有找到匹配的行程"
    override fun monthTrips(count: Int) = "$count 段"
    override val deleteTripTitle = "删除这段行程？"
    override fun deleteTripBody(route: String) = "「$route」会从本机和云端一起移除，删除后无法恢复。"

    override val filterAll = "全部"
    override val filterUpcoming = "待检票"
    override val filterBox = "集票箱"
    override val tearTicket = "检票"
    override val ticketPending = "待检票"
    override val ticketBoxTitle = "集票箱"
    override fun ticketBoxSubtitle(count: Int) = "$count 张票根 · 每一张都去过一个地方"
    override val ticketBoxEmptyTitle = "票箱还是空的"
    override val ticketBoxEmptyBody = "在「待检票」里撕下一张副票，\n剩下的正票就会收进这里。"
    override fun boxCountLabel(count: Int) = "$count 张票根"
    override val noUpcomingTitle = "没有待检票的行程"
    override val noUpcomingBody = "新建一段还没出发的行程，\n就能在这里检票、撕下副票。"
    override val tearHint = "按住右侧副票，向右滑动"
    override val tearHintMore = "再撕开一点…"
    override val tearHintRelease = "松手，撕下存根"
    override val tornTitle = "存根已撕下"
    override fun tornBody(route: String) = "「$route」的正票已经收进集票箱，\n登机前记得再看一眼时刻。"
    override val openTicketBox = "打开票箱"
    override val doneWord = "完成"
    override val stubLabel = "存根"
    override val passLabelFlight = "登机牌"
    override val passLabelTrain = "车票"
    override fun tornAtLabel(day: String) = "收于 $day"
    override val takeBack = "取回"
    override fun takeBackBody(route: String) = "「$route」的票根会从集票箱里拿出来，重新变成待检票。"
    override val tookBack = "已取回，可以重新检票"

    override val newTrip = "新行程"
    override val editTrip = "编辑行程"
    override val recordJourney = "记录一段旅程"
    override val editJourney = "修改行程"
    override val lookupHint = "输入航班号/车次可联网自动识别"
    override val recognizeTitle = "识别登机牌 / 车票"
    override val recognizeSubtitle = "选张截图，自动填好车次、日期和起终点"
    override val recognizeBusy = "正在识别…"
    override val recognizeFailed = "没认出车次或航班，换一张更清晰的票面截图试试"
    override val recognizePrivacy = "文字识别在本机完成，图片不会上传"
    override fun recognizeDone(number: String) = "已识别 $number，请核对后保存"
    override val trainTag = "🚄  火车"
    override val flightTag = "✈️  航班"
    override val flightNo = "航班号"
    override val trainNo = "车次"
    override val flightNoHint = "如 CA1234"
    override val trainNoHint = "如 G1"
    override val lookupFlight = "联网查询航线"
    override val lookupStops = "查询全部经停站"
    override val notFoundTrain = "未查到该车次"
    override val notFound = "未查到"
    override fun lookupFailed(msg: String) = "查询失败：$msg"
    override fun recognized(from: String, to: String) = "已识别：$from → $to"
    override val dateLabel = "日期"
    override val fromAirport = "出发机场"
    override val fromStation = "出发车站"
    override val toAirport = "到达机场"
    override val toStation = "到达车站"
    override val noteLabel = "备注"
    override val noteHint = "选填，比如座位、同行人"
    override val formTip = "小提示：火车可先查经停站，再挑上车站与下车站"
    override val departTimeLabel = "出发时间"
    override val arriveTimeLabel = "到达时间"
    override val timeHint = "选填，精确到分钟"
    override val timePick = "选择时间"
    override val nextDay = "次日"
    override fun routeApprox(from: String, to: String) = "该日期暂无排班数据，已按最近航线填入 $from → $to，请核对"
    override val photosTitle = "照片"
    override val photosSubtitle = "机场、车站随手拍"
    override val addPhoto = "添加照片"
    override val photosLocalOnly = "照片只保存在本机，不会上传，也不进云同步与备份"
    override fun photoCount(count: Int) = "$count 张"
    override val photoView = "查看照片"
    override fun stopPickerTitle(no: String) = "$no 经停站"
    override fun stopPickerHint(count: Int) = "先点上车站，再点下车站 · 共 $count 站"
    override val boardHere = "上车"
    override val alightHere = "下车"
    override fun arriveAt(time: String) = "到 $time"
    override fun departAt(time: String) = "发 $time"
    override val searchPlacesHint = "输入关键词联网搜索"

    override val overviewTitle = "足迹总览"
    override fun overviewSubtitle(cities: Int, km: String) = "$cities 座城市 · $km 公里轨迹"
    override val flights = "航班"
    override val trains = "火车"
    override val citiesLabel = "城市"
    override val distanceLabel = "里程"
    override val mapEmpty = "还没有行程轨迹\n记录后这里会画出你的足迹"

    override val meTitle = "我的"
    override val meSubtitle = "关于这个应用与它的两位作者"
    override val appName = "行程足迹"
    override val mitLicense = "MIT 开源许可"
    override val hasUpdate = "有新版本"
    override val updates = "版本更新"
    override val checkingUpdate = "正在向 GitHub 查询…"
    override val networkUnavailable = "网络不可用，请稍后重试"
    override fun updateReady(current: String, latest: String) = "v$current → v$latest 可用"
    override fun upToDate(version: String) = "v$version · 已是最新版本"
    override fun notChecked(version: String) = "v$version · 尚未检查"
    override val viewUpdate = "查看更新"
    override val checkUpdate = "检查更新"
    override val developerRole = "开发 · Android / Kotlin"
    override val designRole = "UI 设计 · 界面与视觉"
    override val authorsTitle = "作者"
    override val openProfile = "打开主页"
    override val repoTitle = "GitHub 仓库"
    override val feedbackTitle = "问题反馈"
    override val feedbackSubtitle = "提交 Issue 告诉我哪里不好用"
    override val webdavBackup = "WebDAV 备份"
    override fun lastBackupAt(time: String) = "上次备份 $time"
    override val davProviders = "坚果云 / Nextcloud / 群晖"
    override val termsTitle = "用户协议与隐私政策"
    override val termsSubtitle = "首次使用需同意"
    override val licenseTitle = "开源许可"
    override val changelogTitle = "版本更新日志"
    override val changelogSubtitle = "查看历史版本"
    override val copyright = "© 2026 行程足迹 · 设计 15018159913-hash · 开发 xiaomingtx2012"
    override val language = "语言"
    override val languageSubtitle = "简体中文"
    override val languageTitle = "选择语言"
    override val languageZh = "简体中文"
    override val languageEn = "English"
    override val newVersionTitle = "发现新版本"
    override val whatsNew = "更新内容"
    override val downloadUpdate = "下载更新"
    override val viewRelease = "查看详情"
    override val remindLater = "稍后再说"
    override val defaultReleaseNotes = "# 本次更新\n· 修复已知问题\n· 优化使用体验"

    override val backupPageTitle = "备份与同步"
    override val davTitle = "WebDAV 备份"
    override val davSubtitle = "坚果云 · Nextcloud · 群晖 都能用"
    override val serverSection = "服务器"
    override val serverUrl = "服务器地址"
    override val account = "账号"
    override val emailHint = "邮箱地址"
    override val password = "密码"
    override val appPasswordHint = "应用密码（非登录密码）"
    override val remoteFolder = "远程目录"
    override val testConnection = "测试连接"
    override val needFields = "请先填写服务器、账号和密码"
    override val connectFailed = "连接失败"
    override val configSaved = "配置已保存"
    override val saveConfigFirst = "请先填写并保存 WebDAV 配置"
    override fun backedUp(count: Int, name: String) = "已备份 $count 条行程（$name）"
    override val backupFailed = "备份失败"
    override val readFailed = "读取失败"
    override fun restoreDone(count: Int) = "恢复完成，当前共 $count 条行程"
    override val restoreFailed = "恢复失败"
    override val dataBackup = "数据备份"
    override fun lastTime(time: String) = "上次 $time"
    override val notBackedUp = "尚未备份"
    override val backupNow = "立即备份到云端"
    override val restoreFromCloud = "从云端恢复"
    override fun latestFile(name: String) = "最近一次：$name"
    override val autoDaily = "每天自动备份"
    override val autoDailySubtitle = "每次打开应用检查，超过 24 小时自动上传一份"
    override val setupGuide = "怎么填"
    override val setupGuideBody =
        "坚果云：服务器填 https://dav.jianguoyun.com/dav/ ，账号是登录邮箱。" +
            "密码要到「账户信息 → 安全选项 → 添加应用」生成第三方应用密码，用登录密码会返回 401。\n\n" +
            "Nextcloud：通常是 https://你的域名/remote.php/dav/files/用户名/ 。\n\n" +
            "群晖：套件中心装 WebDAV Server，地址形如 http://你的IP:5005/ 。\n\n" +
            "备份为明文 JSON，含全部行程。目录不存在会自动创建；每份文件带时间戳，可回退到任一历史版本。"
    override val restorePickTitle = "选择要恢复的备份"
    override val restoreMergeHint = "恢复会与本地行程合并，不会删除本机已有记录"
    override val noBackups = "云端还没有备份文件，先点「立即备份到云端」"

    override val agreementTitle = "用户协议与隐私政策"
    override val agreementDate = "更新日期 2026 年 11 月 28 日 · 版本 1.0"
    override val agreementIntro =
        "欢迎使用「行程足迹」。开始记录你的旅程前，请阅读以下条款。它们用尽量直白的语言写成，说明我们如何对待你的数据。"
    override val agreementFooter = "点击下方「同意并继续」即表示你已阅读并接受上述全部条款。"
    override val agree = "同意并继续"
    override val disagree = "不同意"
    override val agreementClauses = listOf(
        "一、服务说明" to "行程足迹是一款本地优先的个人行程记录工具，帮助你整理自己乘坐过的航班与列车。本应用由个人开发者免费提供，不设账号体系、不含广告、不做商业运营。",
        "二、数据存储与同步" to
            "• 你的行程数据默认仅保存在本机数据库中，卸载应用即随之删除。\n" +
            "• 当你主动点击「云端同步」时，行程数据会加密传输至开发者提供的同步服务。服务端仅以应用自动生成的随机设备标识区分数据归属，不收集姓名、手机号、账号密码、通讯录、精确位置等任何个人身份信息。\n" +
            "• 若你不希望数据离开本机，请不要使用同步功能，其余功能均可正常离线使用。",
        "三、权限用途" to
            "• 网络访问：查询航班与车次、加载地图底图、检查版本更新。\n" +
            "• 网络状态：识别离线场景并给出提示。\n" +
            "• 存储读写：仅在你主动保存或分享足迹卡片时写入图片文件。\n" +
            "应用不申请定位、通讯录、短信、相机、麦克风等权限。",
        "四、第三方服务" to
            "• 中国境内地图底图由高德地图（AutoNavi）提供；境外底图来自 Esri World Street Map。两者均由 osmdroid 渲染，境内坐标绘制前会纠偏到 GCJ-02。\n" +
            "• 车次与经停站数据来自中国铁路 12306 公开查询接口；航班航线来自 adsbdb 公共航空数据库；车站坐标由 OpenStreetMap Nominatim 提供。\n" +
            "• 版本更新检查通过 GitHub Releases 接口完成，请求中不含任何个人信息。\n" +
            "上述第三方服务的数据准确性由其提供方负责。",
        "五、信息准确性" to "航班号、车次与经停信息会随航季与铁路调图变化，查询结果仅供参考，不构成乘车或乘机依据。出行请以承运方官方发布的信息为准。",
        "六、责任限制" to "本应用为免费工具，按「现状」提供，不附带任何明示或默示担保。因使用或无法使用本应用而产生的间接损失，开发者不承担责任。",
        "七、协议更新" to "协议内容修订时版本号会递增，应用将重新请求你确认。若你继续使用，即视为接受更新后的条款。",
        "八、联系我们" to "有任何疑问或数据删除请求，可通过 GitHub 仓库提交 Issue：\ngithub.com/xiaomingtx2012/TravelJournal"
    )

    override val shareTitle = "我的行程足迹"
    override fun shareSummary(count: Int, flights: Int, trains: Int, km: String) =
        "$count 段行程 · $flights 次飞行 · $trains 次火车 · $km 公里"
    override fun shareCounts(count: Int, flights: Int, trains: Int) =
        "$count 段行程 · $flights 次飞行 · $trains 次火车"
    override val shareFooter = "来自「行程足迹」App"
    override val shareSheetTitle = "分享卡片"
    override val shareStyleLabel = "样式"
    override val shareStyleHint = "挑一个顺眼的样式，再分享出去"
    override val styleOcean = "深蓝航线"
    override val styleMidnight = "午夜金线"
    override val stylePaper = "纸白极简"
    override val styleSunset = "日落暖霞"
    override val shareAction = "分享"
    override val generating = "正在生成…"
    override val photoBackupNote = "照片不参与备份：它们只留在你手机里，换设备需要重新添加"

    override val perfTitle = "先测一下这台手机"
    override val perfSubtitle = "同一个版本，在快的手机上丝滑，在慢的手机上可能一卡一卡的。花 3 秒测一下，我帮你选一档合适的。"
    override val perfReady = "准备好就开始"
    override val perfRunning = "正在测…"
    override val perfRunningHint = "别划屏幕，让它自己跑完"
    override val perfIntroBody = "测试会播放一段和平时一样的玻璃动画，并记录每一帧的耗时。结果只存在本机，不会上传。"
    override val perfStart = "开始测试"
    override val perfSkip = "跳过，用默认设置"
    override fun perfStats(p95: Int, jank: Int) =
        "95% 的帧在 ${p95}ms 内完成 · 卡顿帧 $jank%"
    override val perfDeviceLabel = "这台设备"
    override val perfChoose = "选择画质"
    override val perfRich = "精致"
    override val perfRichDesc = "完整玻璃质感：扫光、色散、更深的阴影与更长的转场"
    override val perfBalanced = "均衡"
    override val perfBalancedDesc = "玻璃质感与流畅度兼顾，大多数手机选这个"
    override val perfSmooth = "流畅优先"
    override val perfSmoothDesc = "关掉扫光、色散和缩放，转场只淡入淡出，最省性能"
    override val perfRecommended = "推荐"
    override val perfConfirm = "就用这档"
    override val perfChangeLater = "之后可以在「我的 → 画质与流畅度」里随时改"
    override val perfSettingTitle = "画质与流畅度"
    override fun perfSettingSubtitle(name: String) = "当前：$name"
    override val perfRerun = "重新测试"
}

object EnStrings : Strings {
    override val back = "Back"
    override val cancel = "Cancel"
    override val confirm = "Done"
    override val save = "Save"
    override val delete = "Delete"

    override val tabTrips = "Trips"
    override val tabMap = "Map"
    override val tabMe = "Me"

    override val listEmptySubtitle = "Where every journey begins"
    override fun listSummary(count: Int, km: String) = "$count trips · about $km km"
    override val shareCard = "Share card"
    override val shareChooser = "Share my footprints"
    override val shareFailed = "Couldn't create the share card"
    override val cloudSync = "Cloud sync"
    override fun synced(count: Int) = "Synced $count trips"
    override fun syncFailed(msg: String) = "Sync failed: $msg"
    override val emptyTitle = "No trips yet"
    override val emptyBody = "Tap + at the bottom right to log your first trip.\nEnter a flight or train number to fill in the route."
    override val addTrip = "Add trip"
    override val flightWord = "Flight"
    override val trainWord = "Train"
    override val searchTripsHint = "Search station, flight or train"
    override val searchEmpty = "No matching trips"
    override fun monthTrips(count: Int) = if (count == 1) "1 trip" else "$count trips"
    override val deleteTripTitle = "Delete this trip?"
    override fun deleteTripBody(route: String) = "\u201C$route\u201D will be removed from this device and the cloud. This can't be undone."

    override val filterAll = "All"
    override val filterUpcoming = "To board"
    override val filterBox = "Ticket box"
    override val tearTicket = "Check in"
    override val ticketPending = "To board"
    override val ticketBoxTitle = "Ticket box"
    override fun ticketBoxSubtitle(count: Int) =
        if (count == 1) "1 stub · every one went somewhere" else "$count stubs · every one went somewhere"
    override val ticketBoxEmptyTitle = "The box is empty"
    override val ticketBoxEmptyBody = "Tear a stub off under \"To board\"\nand the rest of the ticket lands here."
    override fun boxCountLabel(count: Int) = if (count == 1) "1 stub kept" else "$count stubs kept"
    override val noUpcomingTitle = "Nothing to board"
    override val noUpcomingBody = "Add a trip that hasn't departed yet\nand you can check in and tear a stub here."
    override val tearHint = "Hold the stub and slide it right"
    override val tearHintMore = "A little further…"
    override val tearHintRelease = "Let go to tear it off"
    override val tornTitle = "Stub torn off"
    override fun tornBody(route: String) = "The ticket for \u201C$route\u201D is now in your ticket box.\nDouble-check the time before you board."
    override val openTicketBox = "Open the box"
    override val doneWord = "Done"
    override val stubLabel = "STUB"
    override val passLabelFlight = "Boarding pass"
    override val passLabelTrain = "Rail ticket"
    override fun tornAtLabel(day: String) = "Kept $day"
    override val takeBack = "Take back"
    override fun takeBackBody(route: String) = "The stub for \u201C$route\u201D will leave the box and become boardable again."
    override val tookBack = "Taken back — you can tear it again"

    override val newTrip = "New trip"
    override val editTrip = "Edit trip"
    override val recordJourney = "Log a journey"
    override val editJourney = "Edit this journey"
    override val lookupHint = "Enter a flight or train number to fill it in automatically"
    override val recognizeTitle = "Read a ticket photo"
    override val recognizeSubtitle = "Pick a screenshot or photo — number, date and route fill in automatically"
    override val recognizeBusy = "Reading…"
    override val recognizeFailed = "Couldn't find a train or flight number — try a clearer ticket screenshot"
    override val recognizePrivacy = "Text recognition runs on this device; nothing is uploaded"
    override fun recognizeDone(number: String) = "Found $number — check the fields before saving"
    override val trainTag = "🚄  Train"
    override val flightTag = "✈️  Flight"
    override val flightNo = "Flight number"
    override val trainNo = "Train number"
    override val flightNoHint = "e.g. CA1234"
    override val trainNoHint = "e.g. G1"
    override val lookupFlight = "Look up the route"
    override val lookupStops = "Show all stops"
    override val notFoundTrain = "No train found for that number"
    override val notFound = "Not found"
    override fun lookupFailed(msg: String) = "Lookup failed: $msg"
    override fun recognized(from: String, to: String) = "Found: $from → $to"
    override val dateLabel = "Date"
    override val fromAirport = "Departure airport"
    override val fromStation = "Departure station"
    override val toAirport = "Arrival airport"
    override val toStation = "Arrival station"
    override val noteLabel = "Note"
    override val noteHint = "Optional, e.g. seat or travel companions"
    override val formTip = "Tip: for trains, load the stops first, then pick where you boarded and alighted."
    override val departTimeLabel = "Departure time"
    override val arriveTimeLabel = "Arrival time"
    override val timeHint = "Optional, precise to the minute"
    override val timePick = "Pick a time"
    override val nextDay = "next day"
    override fun routeApprox(from: String, to: String) = "No schedule for that date — filled in the most recent route $from → $to, please check it"
    override val photosTitle = "Photos"
    override val photosSubtitle = "Snapshots of airports and stations"
    override val addPhoto = "Add photos"
    override val photosLocalOnly = "Photos stay on this device. They are never uploaded, synced or backed up."
    override fun photoCount(count: Int) = "$count photos"
    override val photoView = "View photo"
    override fun stopPickerTitle(no: String) = "$no stops"
    override fun stopPickerHint(count: Int) = "Tap the boarding stop, then the alighting stop · $count stops"
    override val boardHere = "Board"
    override val alightHere = "Alight"
    override fun arriveAt(time: String) = "arr. $time"
    override fun departAt(time: String) = "dep. $time"
    override val searchPlacesHint = "Search online"

    override val overviewTitle = "Footprint map"
    override fun overviewSubtitle(cities: Int, km: String) = "$cities cities · $km km travelled"
    override val flights = "Flights"
    override val trains = "Trains"
    override val citiesLabel = "Cities"
    override val distanceLabel = "Distance"
    override val mapEmpty = "No routes yet.\nYour footprints will appear here once you log a trip."

    override val meTitle = "Me"
    override val meSubtitle = "About this app and its two authors"
    override val appName = "Travel Journal"
    override val mitLicense = "MIT licensed"
    override val hasUpdate = "Update"
    override val updates = "Updates"
    override val checkingUpdate = "Asking GitHub…"
    override val networkUnavailable = "Network unavailable. Please try again later."
    override fun updateReady(current: String, latest: String) = "v$current → v$latest available"
    override fun upToDate(version: String) = "v$version · up to date"
    override fun notChecked(version: String) = "v$version · not checked"
    override val viewUpdate = "View update"
    override val checkUpdate = "Check for updates"
    override val developerRole = "Development · Android / Kotlin"
    override val designRole = "UI design · interface & visuals"
    override val authorsTitle = "Authors"
    override val openProfile = "Open profile"
    override val repoTitle = "GitHub repository"
    override val feedbackTitle = "Feedback"
    override val feedbackSubtitle = "Open an issue and tell me what isn't working"
    override val webdavBackup = "WebDAV backup"
    override fun lastBackupAt(time: String) = "Last backup $time"
    override val davProviders = "Jianguoyun / Nextcloud / Synology"
    override val termsTitle = "Terms & privacy policy"
    override val termsSubtitle = "Required on first launch"
    override val licenseTitle = "Open-source license"
    override val changelogTitle = "Release notes"
    override val changelogSubtitle = "Browse past releases"
    override val copyright = "© 2026 Travel Journal · Design 15018159913-hash · Code xiaomingtx2012"
    override val language = "Language"
    override val languageSubtitle = "English"
    override val languageTitle = "Choose language"
    override val languageZh = "简体中文"
    override val languageEn = "English"
    override val newVersionTitle = "Update available"
    override val whatsNew = "What's new"
    override val downloadUpdate = "Download update"
    override val viewRelease = "View release"
    override val remindLater = "Later"
    override val defaultReleaseNotes = "# What's new\n· Bug fixes\n· Performance improvements"

    override val backupPageTitle = "Backup & sync"
    override val davTitle = "WebDAV backup"
    override val davSubtitle = "Works with Jianguoyun, Nextcloud and Synology"
    override val serverSection = "Server"
    override val serverUrl = "Server URL"
    override val account = "Account"
    override val emailHint = "Email address"
    override val password = "Password"
    override val appPasswordHint = "App password (not your login password)"
    override val remoteFolder = "Remote folder"
    override val testConnection = "Test connection"
    override val needFields = "Fill in the server, account and password first"
    override val connectFailed = "Connection failed"
    override val configSaved = "Settings saved"
    override val saveConfigFirst = "Fill in and save your WebDAV settings first"
    override fun backedUp(count: Int, name: String) = "Backed up $count trips ($name)"
    override val backupFailed = "Backup failed"
    override val readFailed = "Couldn't read the folder"
    override fun restoreDone(count: Int) = "Restore complete, $count trips in total"
    override val restoreFailed = "Restore failed"
    override val dataBackup = "Data backup"
    override fun lastTime(time: String) = "Last $time"
    override val notBackedUp = "No backup yet"
    override val backupNow = "Back up to cloud now"
    override val restoreFromCloud = "Restore from cloud"
    override fun latestFile(name: String) = "Latest: $name"
    override val autoDaily = "Daily automatic backup"
    override val autoDailySubtitle = "Checked at launch; uploads one copy every 24 hours"
    override val setupGuide = "How to fill this in"
    override val setupGuideBody =
        "Jianguoyun: server https://dav.jianguoyun.com/dav/ , account is your login email. " +
            "Generate a third-party app password under Account → Security → Add application; your login password returns 401.\n\n" +
            "Nextcloud: usually https://your-domain/remote.php/dav/files/username/ .\n\n" +
            "Synology: install WebDAV Server from Package Center; the address looks like http://your-ip:5005/ .\n\n" +
            "Backups are plain JSON containing every trip. Missing folders are created automatically, and each file carries a timestamp so you can roll back to any earlier version."
    override val restorePickTitle = "Choose a backup to restore"
    override val restoreMergeHint = "Restoring merges with your local trips; nothing on this device is deleted"
    override val noBackups = "No backups in the cloud yet. Tap \"Back up to cloud now\" first."

    override val agreementTitle = "Terms & Privacy Policy"
    override val agreementDate = "Updated 28 November 2026 · Version 1.0"
    override val agreementIntro =
        "Welcome to Travel Journal. Before you start recording your journeys, please read the terms below. They are written in plain language and explain how we treat your data."
    override val agreementFooter = "Tapping \"Agree and continue\" below confirms that you have read and accept all of the terms above."
    override val agree = "Agree and continue"
    override val disagree = "Disagree"
    override val agreementClauses = listOf(
        "1. The service" to "Travel Journal is a local-first personal travel log that helps you keep track of the flights and trains you have taken. It is provided free of charge by an individual developer: there are no user accounts, no advertising and no commercial operation.",
        "2. Data storage and sync" to
            "• Your trips are stored only in the database on this device by default, and are removed when you uninstall the app.\n" +
            "• When you tap \"Cloud sync\", your trips are transmitted over an encrypted connection to the sync service provided by the developer. The server distinguishes data ownership only by a random device identifier generated by the app; it does not collect names, phone numbers, credentials, contacts, precise location or any other personally identifying information.\n" +
            "• If you prefer your data to stay on this device, simply don't use sync — everything else works fully offline.",
        "3. Permissions" to
            "• Network access: looking up flights and trains, loading map tiles, checking for updates.\n" +
            "• Network state: detecting offline situations and telling you about them.\n" +
            "• Storage: writing an image file only when you save or share a footprint card.\n" +
            "The app does not request location, contacts, SMS, camera or microphone permissions.",
        "4. Third-party services" to
            "• Map tiles inside mainland China are served by Amap (AutoNavi); tiles outside China come from Esri World Street Map. Both are rendered by osmdroid, with Chinese coordinates offset-corrected to GCJ-02 before drawing.\n" +
            "• Train and stop data come from the public China Railway 12306 query endpoints; flight routes come from the public adsbdb aviation database; station coordinates are provided by OpenStreetMap Nominatim.\n" +
            "• Update checks use the GitHub Releases API and contain no personal information.\n" +
            "Accuracy of the data from these third parties is the responsibility of their providers.",
        "5. Accuracy of information" to "Flight numbers, train numbers and stop lists change with airline seasons and railway timetables. Lookup results are for reference only and must not be used as a basis for boarding. Always rely on information published by the carrier.",
        "6. Limitation of liability" to "This app is a free tool provided \"as is\", without any express or implied warranty. The developer is not liable for indirect losses arising from the use of, or inability to use, the app.",
        "7. Changes to these terms" to "When these terms are revised the version number increases and the app will ask you to confirm again. Continued use means you accept the updated terms.",
        "8. Contact" to "For questions or data-deletion requests, open an issue on the GitHub repository:\ngithub.com/xiaomingtx2012/TravelJournal"
    )

    override val shareTitle = "My travel footprints"
    override fun shareSummary(count: Int, flights: Int, trains: Int, km: String) =
        "$count trips · $flights flights · $trains trains · $km km"
    override fun shareCounts(count: Int, flights: Int, trains: Int) =
        "$count trips · $flights flights · $trains trains"
    override val shareFooter = "From the Travel Journal app"
    override val shareSheetTitle = "Share card"
    override val shareStyleLabel = "Style"
    override val shareStyleHint = "Pick a look you like, then share it"
    override val styleOcean = "Ocean route"
    override val styleMidnight = "Midnight gold"
    override val stylePaper = "Paper white"
    override val styleSunset = "Sunset glow"
    override val shareAction = "Share"
    override val generating = "Rendering…"
    override val photoBackupNote = "Photos aren't backed up — they live only on this phone, so you'll need to add them again on a new device"

    override val perfTitle = "Let's size up this phone"
    override val perfSubtitle = "Same app, but it can feel silky on a fast phone and choppy on a slow one. A 3-second test lets me pick a level that suits it."
    override val perfReady = "Ready when you are"
    override val perfRunning = "Measuring…"
    override val perfRunningHint = "Keep your hands off the screen"
    override val perfIntroBody = "The test plays the same glass animation you get in normal use and records how long each frame takes. Results stay on this device."
    override val perfStart = "Run the test"
    override val perfSkip = "Skip and use defaults"
    override fun perfStats(p95: Int, jank: Int) =
        "95% of frames finished within ${p95}ms · $jank% janky"
    override val perfDeviceLabel = "This device"
    override val perfChoose = "Pick a quality level"
    override val perfRich = "Rich"
    override val perfRichDesc = "Full glass: moving sheen, edge dispersion, deeper shadows, longer transitions"
    override val perfBalanced = "Balanced"
    override val perfBalancedDesc = "Good glass, good speed — the right pick for most phones"
    override val perfSmooth = "Smooth first"
    override val perfSmoothDesc = "No sheen, no dispersion, no scaling; transitions fade only. Cheapest to draw"
    override val perfRecommended = "Best"
    override val perfConfirm = "Use this level"
    override val perfChangeLater = "You can change it later under Me → Quality & smoothness"
    override val perfSettingTitle = "Quality & smoothness"
    override fun perfSettingSubtitle(name: String) = "Current: $name"
    override val perfRerun = "Run the test again"
}

val LocalStrings = staticCompositionLocalOf<Strings> { ZhStrings }
