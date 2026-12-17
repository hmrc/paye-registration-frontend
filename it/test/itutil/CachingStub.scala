/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package itutil

import com.github.tomakehurst.wiremock.client.WireMock._
import com.github.tomakehurst.wiremock.stubbing.StubMapping
import models.api.SessionMap
import models.external.{CompanyRegistrationProfile, CurrentProfile}
import org.mongodb.scala.bson.BsonDocument
import org.scalatest.BeforeAndAfterEach
import play.api.libs.json._
import repositories.SessionRepository
import uk.gov.hmrc.crypto.Sensitive
import uk.gov.hmrc.mongo.test.MongoSupport

import java.util.concurrent.TimeUnit
import scala.concurrent.duration._
import scala.concurrent.{Await, ExecutionContext, Future}

trait CachingStub extends MongoSupport with BeforeAndAfterEach {
  self: IntegrationSpecBase =>

  lazy val ec: ExecutionContext = ExecutionContext.global
  val defaultTimeout: FiniteDuration = new FiniteDuration(5, TimeUnit.SECONDS)

  override def beforeEach(): Unit = {
    super.beforeEach()
    resetWiremock()
  }

  def customAwait[A](future: Future[A])(implicit timeout: Duration): A = Await.result(future, timeout)

  def stubPayeRegDocumentStatus(regId: String): StubMapping = {
    val payeRegUrl = s"/paye-registration/$regId/status"
    stubFor(get(urlMatching(payeRegUrl))
      .willReturn(
        aResponse()
          .withStatus(200)
          .withBody(
            s"""
               |{
               |  "status" : "draft"
               |}
             """.stripMargin
          )
      )
    )
  }

  case class SensitiveT[T](override val decryptedValue: T) extends Sensitive[T]

}
