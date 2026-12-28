package me.sbarthol.conf

import org.rogach.scallop.ScallopConf

class WebCrawlerConf(arguments: Seq[String]) extends ScallopConf(arguments) {

  banner("""This program is a web crawler that takes as input list of links as a
      |starting point. It then downloads the links and stores the contents
      |as well as an inverted index in an index file.
      |""".stripMargin)

  val maxConcurrentSockets = opt[Int](
    name = "maxConcurrentSockets",
    noshort = true,
    descr =
      "The maximum number of sockets that the program will open simultaneously. Defaults to 30.",
    default = Some(30),
    validate = _ >= 1,
    argName = "max"
  )

  val indexPath = opt[String](
    name = "indexPath",
    noshort = true,
    descr = "The path of the search index file. Defaults to 'data/index.gz'.",
    default = Some("data/index.gz"),
    validate = _.nonEmpty,
    argName = "path"
  )

  val maxPages = opt[Int](
    name = "maxPages",
    noshort = true,
    descr = "The crawler stops after storing this many pages. Defaults to 1000.",
    default = Some(1000),
    validate = _ >= 1,
    argName = "max"
  )

  val sourceFilepaths = trailArg[List[String]](
    name = "sourceFilepaths",
    descr = "The list of filepaths of the sources containing the source links.",
    validate = l => { l.nonEmpty && l.forall(_.nonEmpty) },
    required = true
  )

  verify()
}
