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

package helpers.fixtures

import models.api.SessionMap
import models.external.{BusinessProfile, CompanyRegistrationProfile, CurrentProfile}
import play.api.libs.json.{JsObject, JsValue}
import uk.gov.hmrc.http.cache.client.CacheMap
import uk.gov.hmrc.mongo.cache.CacheItem

import java.time.Instant


trait KeystoreFixture {

  lazy val validCurrentProfileResponse: BusinessProfile = BusinessProfile(
    "12345",
    "ENG"
  )

  val blankSessionMap = SessionMap(
    sessionId = "tstID",
    registrationId = "testRegId",
    transactionId = "testTxId",
    data = Map.empty[String, JsValue]
  )

  def someProfileFor(regId: String) : Option[CurrentProfile] = Some(CurrentProfile(
    regId,
    CompanyRegistrationProfile("held", "txId", None, None),
    "ENG",
    payeRegistrationSubmitted = false,
    incorpStatus = None
  ))

  val currentProfile: CurrentProfile = CurrentProfile(registrationID = "testRegId",
    companyTaxRegistration = CompanyRegistrationProfile("", ""), language = "en", payeRegistrationSubmitted = true, incorpStatus = None)

  val blankCacheItem: CacheItem = CacheItem("tstID",JsObject.empty,Instant.now,Instant.now)

}
