package me.padi.qqlite.revived.hooks.home

import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.shared.model.home.HomeProfile
import me.padi.qqlite.revived.shared.model.home.HomeProfileDetail
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneId

internal suspend fun refreshHomeProfile(loader: ClassLoader) {
    val account = withContext(Dispatchers.IO) { readProfileAccount(loader) } ?: return
    val (runtime, uid, qqNumber) = account
    updateHomeProfile(uid) { it.copy(qqNumber = qqNumber ?: it.qqNumber) }
    val serviceType = loader.findOptionalClass("com.tencent.qqnt.kernel.api.IProfileService") ?: return
    val service = withContext(Dispatchers.IO) {
        runCatching {
            val kernelType = loader.loadClass("com.tencent.qqnt.kernel.api.IKernelService")
            val kernel = runtime.javaClass.getMethod("getRuntimeService", Class::class.java, String::class.java)
                .invoke(runtime, kernelType, "") ?: return@runCatching null
            kernelType.getMethod("getProfileService").invoke(kernel)
        }.getOrNull()
    } ?: return

    withContext(Dispatchers.IO) {
        val native = service.invokeNoArg("getService")
        val options = native?.invokeNoArg("enumCountryOptions") as? List<*>
        Log.d("QQR-RegionProbe", "countryCount=${options?.size} sample=${options?.take(4)}")
    }

    val simple = withContext(Dispatchers.IO) {
        runCatching {
            val cached = serviceType.getMethod("getCoreAndBaseInfo", String::class.java, ArrayList::class.java)
                .invoke(service, "ProfileRuntime", arrayListOf(uid)) as? Map<*, *>
            cached?.get(uid)
        }.getOrNull()
    }
    if (simple != null && runtime.invokeNoArg("getCurrentUid") == uid) {
        updateHomeProfile(uid) { it.withSimpleProfile(simple) }
    }

    val detail = withTimeoutOrNull(12_000L) {
        withContext(Dispatchers.IO) { requestProfileDetail(loader, serviceType, service, uid) }
    } ?: return
    if (runtime.invokeNoArg("getCurrentUid") != uid) return
    updateHomeProfile(uid) { profile ->
        val base = detail.invokeNoArg("getSimpleInfo")?.let(profile::withSimpleProfile) ?: profile
        base.copy(
            qqNumber = detail.profileNumber("getUin")?.takeIf { it > 0L }?.toString() ?: base.qqNumber,
            extendedDetails = detail.invokeNoArg("getCommonExt")?.profileDetails() ?: base.extendedDetails
        )
    }
}

private fun readProfileAccount(loader: ClassLoader): Triple<Any, String, String?>? = runCatching {
    val application = loader.loadClass("mqq.app.MobileQQ").getField("sMobileQQ").get(null) ?: return null
    val runtime = application.invokeNoArg("peekAppRuntime") ?: return null
    val uid = runtime.profileText("getCurrentUid") ?: return null
    val number = runtime.profileText("getCurrentAccountUin")?.takeIf { (it.toLongOrNull() ?: 0L) > 0L }
    Triple(runtime, uid, number)
}.getOrNull()

private suspend fun requestProfileDetail(
    loader: ClassLoader,
    serviceType: Class<*>,
    service: Any,
    uid: String
): Any? {
    val result = CompletableDeferred<Any?>()
    runCatching {
        val source = loader.loadClass("$NATIVE_PROFILE_PACKAGE.Source")
        val business = loader.loadClass("$NATIVE_PROFILE_PACKAGE.ProfileBizType")
        val callbackType = loader.loadClass("$NATIVE_PROFILE_PACKAGE.IDetailInfoCallback")
        val callback = Proxy.newProxyInstance(loader, arrayOf(callbackType)) { proxy, method, args ->
            when (method.name) {
                "onResult" -> {
                    val rows = args?.getOrNull(3) as? Map<*, *>
                    result.complete(rows?.get(uid).takeIf { args?.firstOrNull() == 0 })
                    null
                }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "HomeProfileDetailCallback"
                else -> null
            }
        }
        serviceType.getMethod(
            "fetchUserDetailInfo", String::class.java, ArrayList::class.java, source, ArrayList::class.java, callbackType
        ).invoke(service, "fetchProfileFromService", arrayListOf(uid), source.getField("KSERVER").get(null),
            arrayListOf(business.getField("KALL").get(null)), callback)
    }.onFailure {
        Log.w(ModuleMainKt.TAG, "Unable to request the current QQ profile", it)
        return null
    }
    return result.await()
}

private fun HomeProfile.withSimpleProfile(simple: Any): HomeProfile {
    val core = simple.invokeNoArg("getCoreInfo")
    val base = simple.invokeNoArg("getBaseInfo")
    val status = simple.invokeNoArg("getStatus")
    val membership = simple.invokeNoArg("getVasInfo")
    val details = buildList {
        addProfileDetail("QID", base.profileText("getQid"))
        addProfileDetail("性别", when (base.profileNumber("getSex")) {
            1L -> "男"
            2L -> "女"
            else -> null
        })
        addProfileDetail("年龄", base.profileNumber("getAge")?.takeIf { it in 1..150 }?.let { "${it}岁" })
        addProfileDetail("生日", base?.profileBirthday())
        addProfileDetail("邮箱", base.profileText("getEMail"))
        addProfileDetail("电话", base.profileText("getPhoneNum"))
        addProfileDetail("在线状态", status?.invokeNoArg("getCustomStatus").profileText("getWording")
            ?: status.profileText("getShowName"))
        addProfileDetail("会员", membership?.profileMembership())
    }
    return copy(
        nickName = core.profileText("getNick") ?: nickName,
        qqNumber = simple.profileNumber("getUin")?.takeIf { it > 0L }?.toString() ?: qqNumber,
        signature = if (base == null) signature else base.profileText("getLongNick"),
        basicDetails = details.ifEmpty { if (base == null) basicDetails else emptyList() }
    )
}

private fun Any.profileDetails(): List<HomeProfileDetail> = buildList {
    val info = this@profileDetails
    val location = listOfNotNull(
        info.profileText("getCountry"), info.profileText("getProvince"), info.profileText("getCity")
    ).distinct().joinToString(" ")
    addProfileDetail("所在地", location)
    addProfileDetail("家乡", info.profileText("getHomeTown"))
    addProfileDetail("学校", info.profileText("getCollege"))
    addProfileDetail("职业", info.profileText("getPos"))
    addProfileDetail("兴趣", info.profileText("getInterest"))
    addProfileDetail("地址", info.profileText("getAddress"))
    addProfileDetail("邮编", info.profileText("getPostCode"))
    addProfileDetail("QQ 等级", info.invokeNoArg("getQqLevel")?.profileLevel()?.let { "${it}级" })
    val date = info.profileNumber("getRegTime")?.takeIf { it > 0 }?.let {
        Instant.ofEpochSecond(it).atZone(ZoneId.systemDefault()).toLocalDate()
            .takeIf { day -> day.year >= 1999 && !day.isAfter(LocalDate.now()) }
    }
    addProfileDetail("注册日期", date?.toString())
}

private fun Any.profileBirthday(): String? {
    val month = profileNumber("getBirthdayMonth")?.toInt() ?: return null
    val day = profileNumber("getBirthdayDay")?.toInt() ?: return null
    val year = profileNumber("getBirthdayYear")?.toInt()
    return runCatching {
        val monthDay = MonthDay.of(month, day)
        if (year != null && year in 1900..LocalDate.now().year) LocalDate.of(year, month, day).toString()
        else "${monthDay.monthValue}月${monthDay.dayOfMonth}日"
    }.getOrNull()
}

private fun Any.profileMembership(): String? {
    val kind = when {
        invokeNoArg("getSvipFlag") == true -> "超级会员"
        invokeNoArg("getVipFlag") == true -> "QQ 会员"
        invokeNoArg("getBigClub") == true -> "大会员"
        else -> return null
    }
    val level = profileNumber(if (kind == "大会员") "getBigClubLevel" else "getVipLevel")
    val yearly = if (invokeNoArg("getYearVipFlag") == true) "年费" else ""
    return "$yearly$kind" + (level?.takeIf { it > 0 }?.let { " $it 级" } ?: "")
}

private fun Any.profileLevel(): Int? {
    val crown = profileNumber("getCrownNum")?.toInt() ?: return null
    val sun = profileNumber("getSunNum")?.toInt() ?: return null
    val moon = profileNumber("getMoonNum")?.toInt() ?: return null
    val star = profileNumber("getStarNum")?.toInt() ?: return null
    return (crown * 64 + sun * 16 + moon * 4 + star).takeIf { it > 0 }
}

private fun MutableList<HomeProfileDetail>.addProfileDetail(label: String, value: String?) {
    if (!value.isNullOrBlank()) add(HomeProfileDetail(label, value))
}

private fun Any?.profileText(method: String): String? =
    (this?.invokeNoArg(method) as? String)?.trim()?.takeIf { it.isNotEmpty() && it != "0" }

private fun Any?.profileNumber(method: String): Long? =
    (this?.invokeNoArg(method) as? Number)?.toLong()

private const val NATIVE_PROFILE_PACKAGE = "com.tencent.qqnt.kernel.nativeinterface"
