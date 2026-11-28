package cn.traveljournal.app

import cn.traveljournal.app.data.WebDavClient
import cn.traveljournal.app.data.WebDavConfig
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * WebDAV 协议层测试：验证目录拼接、PROPFIND 解析、PUT 上传和错误翻译。
 * 这些是最容易在真实服务器上翻车的部分，用 MockWebServer 固定下来。
 */
class WebDavTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun cfg(folder: String = "TravelJournal") = WebDavConfig(
        server = server.url("/dav").toString(),
        user = "user@example.com",
        password = "app-password",
        folder = folder
    )

    private val propfindXml = """<?xml version="1.0" encoding="utf-8"?>
<d:multistatus xmlns:d="DAV:">
  <d:response>
    <d:href>/dav/TravelJournal/</d:href>
    <d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat>
  </d:response>
  <d:response>
    <d:href>/dav/TravelJournal/traveljournal-20261120-091500.json</d:href>
    <d:propstat><d:prop>
      <d:getcontentlength>8190</d:getcontentlength>
      <d:getlastmodified>Fri, 20 Nov 2026 01:15:00 GMT</d:getlastmodified>
    </d:prop></d:propstat>
  </d:response>
  <d:response>
    <d:href>/dav/TravelJournal/traveljournal-20261128-203512.json</d:href>
    <d:propstat><d:prop>
      <d:getcontentlength>8421</d:getcontentlength>
      <d:getlastmodified>Sat, 28 Nov 2026 12:35:12 GMT</d:getlastmodified>
    </d:prop></d:propstat>
  </d:response>
</d:multistatus>"""

    @Test
    fun listParsesFilesAndSortsByTimeDesc() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(207).setBody(propfindXml))

        val result = WebDavClient.list(cfg())

        assertTrue("请求应成功: ${result.exceptionOrNull()?.message}", result.isSuccess)
        val files = result.getOrThrow()
        // 目录项被过滤，只留两个 .json
        assertEquals(2, files.size)
        // 时间新的排在前面
        assertEquals("traveljournal-20261128-203512.json", files[0].name)
        assertEquals(8421L, files[0].size)
        assertEquals("traveljournal-20261120-091500.json", files[1].name)

        val request = server.takeRequest()
        assertEquals("PROPFIND", request.method)
        assertEquals("/dav/TravelJournal/", request.path)
        assertEquals("1", request.getHeader("Depth"))
        assertTrue(request.getHeader("Authorization")!!.startsWith("Basic "))
    }

    @Test
    fun uploadPutsJsonToTimestampedName() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(201))

        val payload = """{"version":1,"trips":[]}"""
        val result = WebDavClient.upload(cfg(), "traveljournal-20261128-203512.json", payload)

        assertTrue("上传应成功: ${result.exceptionOrNull()?.message}", result.isSuccess)

        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/dav/TravelJournal/traveljournal-20261128-203512.json", request.path)
        assertEquals(payload, request.body.readUtf8())
        assertTrue(request.getHeader("Content-Type")!!.startsWith("application/json"))
    }

    @Test
    fun uploadCreatesFolderWhenMissing() = runBlocking {
        // 第一次 PUT 回 409，客户端应建目录后重试
        server.enqueue(MockResponse().setResponseCode(409))
        server.enqueue(MockResponse().setResponseCode(201))  // MKCOL
        server.enqueue(MockResponse().setResponseCode(201))  // 重试 PUT

        val result = WebDavClient.upload(cfg(), "a.json", "{}")

        assertTrue("应在建目录后重试成功: ${result.exceptionOrNull()?.message}", result.isSuccess)
        assertEquals("PUT", server.takeRequest().method)
        assertEquals("MKCOL", server.takeRequest().method)
        assertEquals("PUT", server.takeRequest().method)
    }

    @Test
    fun unauthorizedIsTranslatedToReadableMessage() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401))

        val result = WebDavClient.test(cfg())

        assertTrue(result.isFailure)
        val msg = result.exceptionOrNull()?.message.orEmpty()
        assertTrue("错误信息应提示应用密码: $msg", msg.contains("应用密码"))
    }

    @Test
    fun emptyFolderMeansRootPath() {
        val c = WebDavConfig("https://dav.example.com/dav/", "u", "p", "")
        assertEquals("/", c.dirPath)
        assertEquals("https://dav.example.com/dav/", c.dirUrl)
        assertEquals("https://dav.example.com/dav/backup.json", c.fileUrl("backup.json"))
    }

    @Test
    fun nestedFolderIsNormalized() {
        val c = WebDavConfig("https://dav.example.com/dav", "u", "p", "/apps/travel/")
        assertEquals("/apps/travel/", c.dirPath)
        assertEquals("https://dav.example.com/dav/apps/travel/", c.dirUrl)
    }
}
