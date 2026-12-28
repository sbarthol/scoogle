package me.sbarthol.actors

import akka.actor.SupervisorStrategy.Stop
import akka.actor.{Actor, ActorLogging, OneForOneStrategy, Props}
import akka.routing.RoundRobinPool
import me.sbarthol.actors.MasterActor.{Error, Increment, Put, RateLimited, Remove, Status}
import me.sbarthol.source.Source
import me.sbarthol.utils.{IndexStore, NettyClient}

class MasterActor(
    sources: List[Source],
    indexPath: String,
    maxPages: Int,
    maxConcurrentSockets: Int
) extends Actor
    with ActorLogging {

  private val store = IndexStore.create(indexPath)

  sys.addShutdownHook {
    store.close()
    log.debug("Database was shut down")
  }

  override val supervisorStrategy: OneForOneStrategy =
    OneForOneStrategy(maxNrOfRetries = 3, loggingEnabled = true) { case _: Exception =>
      Stop
    }

  private val dbActorManager =
    context.actorOf(
      RoundRobinPool(10).props(
        Props(new DBActor(store))
      ),
      "DBActorManager"
    )

  private val parserActorManager =
    context.actorOf(
      RoundRobinPool(10).props(
        Props(
          new ParserActor(dbActorManager = dbActorManager)
        )
      ),
      "ParserActorManager"
    )

  private val getterActor =
    context.actorOf(
      props = Props(
        new GetterActor(
          client = NettyClient.client,
          maxConcurrentConnections = maxConcurrentSockets
        )
      ),
      name = "Getter"
    )

  private val linkCheckerActor =
    context.actorOf(props = Props(new LinkCheckerActor), name = "LinkChecker")

  context.actorOf(
    props = Props(
      new MonitorActor
    ),
    name = "Monitor"
  )

  sources.foreach(source => {
    context.actorOf(
      props = Props(
        new SchedulerActor(
          source = source.link,
          maxDepth = source.depth,
          getterActor = getterActor,
          linkCheckerActor = linkCheckerActor,
          parserActorManager = parserActorManager
        )
      )
    )
  })

  private var downloading = 0
  private var completed = 0
  private var failed = 0
  private var idleChecks = 0
  private var stopping = false

  log.debug(s"Started web crawler for the following sources: $sources")

  override def receive: Receive = {

    case Status =>
      sender ! MonitorActor.Status(
        downloading = downloading,
        completed = completed,
        failed = failed
      )
      idleChecks = if (downloading == 0 && completed + failed > 0) idleChecks + 1 else 0
      if (store.size >= maxPages || idleChecks >= 3) stop("finished")

    case RateLimited =>
      stop("the website is rate limiting us")

    case Put(n) =>
      downloading = downloading + n

    case Remove =>
      downloading = downloading - 1

    case Increment =>
      completed = completed + 1

    case Error =>
      failed = failed + 1
  }

  private def stop(reason: String): Unit = {
    if (!stopping) {
      stopping = true
      log.info(s"Stopping with ${store.size} pages stored: $reason")
      // Exit from another thread, because the shutdown hook closes the index file.
      new Thread(() => sys.exit(0)).start()
    }
  }
}

object MasterActor {

  case object RateLimited
  case class Put(n: Int)
  case object Remove
  case object Error
  case object Increment
  case object Status
}
