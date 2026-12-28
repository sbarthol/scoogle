package me.sbarthol

import actors.DBActor
import akka.actor.{ActorSystem, Props}
import conf.ServerConf
import utils.{HttpServer, IndexStore}

import scala.concurrent.ExecutionContextExecutor

object Server {

  def main(args: Array[String]): Unit = {

    val conf = new ServerConf(args)
    implicit val system: ActorSystem = ActorSystem("Server")
    implicit val ec: ExecutionContextExecutor = system.dispatcher

    val store = IndexStore.load(conf.indexPath())

    implicit val dbActor = system.actorOf(
      props = Props(
        new DBActor(store)
      ),
      name = "db"
    )

    HttpServer.startServer(interface = conf.serverInterface(), port = conf.serverPort())
  }

  private class Server
}
