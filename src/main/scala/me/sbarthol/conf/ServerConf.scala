package me.sbarthol.conf

import org.rogach.scallop.ScallopConf

class ServerConf(arguments: Seq[String]) extends ScallopConf(arguments) {

  banner(
    """This program is a server that answers
      | hosts the static webpage and answers
      | requests using a prebuilt index file""".stripMargin
  )

  val serverInterface = opt[String](
    name = "serverInterface",
    noshort = true,
    descr = "The interface on which the server listens. Defaults to 'localhost'.",
    default = Some("localhost"),
    validate = _.nonEmpty,
    argName = "serverInterface"
  )

  val serverPort = opt[Int](
    name = "serverPort",
    noshort = true,
    descr = "The port number on which the server listens. Defaults to 8080.",
    default = Some(8080),
    validate = p => { p >= 0 && p <= (1 << 16) },
    argName = "serverPort"
  )

  val indexPath = opt[String](
    name = "indexPath",
    noshort = true,
    descr = "The path of the search index file. Defaults to 'data/index.gz'.",
    default = Some("data/index.gz"),
    validate = _.nonEmpty,
    argName = "path"
  )

  verify()
}
