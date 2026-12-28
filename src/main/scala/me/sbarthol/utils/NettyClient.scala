package me.sbarthol.utils

import com.ning.http.client.{AsyncHttpClient, AsyncHttpClientConfig}

import java.util.concurrent.Executors

object NettyClient {

  lazy val client = new AsyncHttpClient(
    new AsyncHttpClientConfig.Builder()
      .setFollowRedirect(true)
      .setUserAgent("ScoogleDemoCrawler/1.0 (https://github.com/sbarthol/scoogle)")
      // Todo: Try to use the same executor as the akka dispatcher
      .setExecutorService(Executors.newCachedThreadPool())
      .build()
  )
}
