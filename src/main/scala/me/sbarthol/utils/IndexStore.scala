package me.sbarthol.utils

import me.sbarthol.actors.DBActor.Score
import org.slf4j.LoggerFactory

import java.io._
import java.util.zip.{GZIPInputStream, GZIPOutputStream}
import scala.collection.mutable

/** Stores websites and their inverted index in a single compressed file.
  *
  * The crawler writes the file once. The server loads it into memory at startup, so no
  * external database is needed.
  */
object IndexStore {

  private val log = LoggerFactory.getLogger(classOf[IndexStore])

  def create(path: String): IndexStore = {
    val file = new File(path).getAbsoluteFile
    file.getParentFile.mkdirs()
    val out = new DataOutputStream(
      new GZIPOutputStream(new BufferedOutputStream(new FileOutputStream(file)))
    )
    new IndexStore(Some(out))
  }

  def load(path: String): IndexStore = {

    val store = new IndexStore(None)
    val in = new DataInputStream(
      new BufferedInputStream(new GZIPInputStream(new FileInputStream(path)))
    )
    try {
      while (in.readBoolean()) {
        val hash = readString(in)
        val website = Website(
          title = readString(in),
          text = readString(in),
          link = readString(in)
        )
        val words = List.fill(in.readInt())((readString(in), in.readInt()))
        store.add(hash, website, words)
      }
    } finally in.close()
    log.info(s"Loaded ${store.size} websites from $path")
    store
  }

  // DataOutputStream.writeUTF is limited to 64KB, which is too short for some pages.
  private def writeString(out: DataOutputStream, s: String): Unit = {
    val bytes = s.getBytes("UTF-8")
    out.writeInt(bytes.length)
    out.write(bytes)
  }

  private def readString(in: DataInputStream): String = {
    val bytes = new Array[Byte](in.readInt())
    in.readFully(bytes)
    new String(bytes, "UTF-8")
  }

  private case class Website(title: String, text: String, link: String)
}

class IndexStore private (out: Option[DataOutputStream]) {

  import IndexStore._

  private val websites = mutable.HashMap[String, Website]()
  private val invertedIndex = mutable.HashMap[String, mutable.HashMap[String, Int]]()
  private var closed = false

  def size: Int = synchronized(websites.size)

  def put(
      hash: String,
      link: String,
      text: String,
      title: String,
      words: List[(String, Int)]
  ): Unit = synchronized {

    if (!closed && !websites.contains(hash)) {
      out.foreach { o =>
        o.writeBoolean(true)
        List(hash, title, text, link).foreach(writeString(o, _))
        o.writeInt(words.size)
        words.foreach { case (word, count) =>
          writeString(o, word)
          o.writeInt(count)
        }
      }
      add(hash, Website(title = title, text = text, link = link), words)
    }
  }

  private def add(hash: String, website: Website, words: List[(String, Int)]): Unit = {
    websites.put(hash, website)
    words.foreach { case (word, count) =>
      invertedIndex.getOrElseUpdate(word, mutable.HashMap()).put(hash, count)
    }
  }

  def getWebsite(hash: String): (String, String, String) = synchronized {
    val Website(title, text, link) = websites(hash)
    (title, text, link)
  }

  /** Finds the websites that contain every word. */
  def getHashes(words: List[String]): List[(String, Score)] = synchronized {

    val matches =
      words.map(word => invertedIndex.getOrElse(word, mutable.HashMap[String, Int]()))

    matches.minBy(_.size).keys.toList.collect {
      case hash if matches.forall(_.contains(hash)) =>
        val counts = matches.map(_(hash))
        (hash, Score(minFreq = counts.min, sumFreq = counts.sum))
    }
  }

  def close(): Unit = synchronized {
    if (!closed) {
      closed = true
      out.foreach { o =>
        o.writeBoolean(false)
        o.close()
      }
    }
  }
}
