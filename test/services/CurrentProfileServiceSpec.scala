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

package services

import config.AppConfig
import enums.{CacheKeys, IncorporationStatus, PAYEStatus}
import helpers.{PayeComponentSpec, PayeFakedApp}
import models.api.SessionMap
import models.external.{BusinessProfile, CompanyRegistrationProfile, CurrentProfile}
import org.mockito.ArgumentMatchers
import org.mockito.Mockito.{verify, when}
import play.api.libs.json.{JsValue, Json}
import play.api.mvc.AnyContentAsEmpty
import play.api.test.FakeRequest
import uk.gov.hmrc.http.{ForbiddenException, HeaderCarrier, NotFoundException}

import scala.concurrent.{ExecutionContext, Future}

class CurrentProfileServiceSpec extends PayeComponentSpec with PayeFakedApp {

  class Setup {
    val service: CurrentProfileService = new CurrentProfileService(
      businessRegistrationConnector = mockBusinessRegistrationConnector,
      payeRegistrationConnector = mockPAYERegConnector,
      sessionCacheService = mockSessionCacheService,
      companyRegistrationConnector = mockCompRegConnector,
      incorporationInformationConnector = mockIncorpInfoConnector
    ) {
      override implicit val appConfig: AppConfig = injAppConfig
      override implicit val ec: ExecutionContext = scala.concurrent.ExecutionContext.Implicits.global
    }
  }

  implicit val request: FakeRequest[AnyContentAsEmpty.type] = FakeRequest()

  val validBusinessProfile: BusinessProfile = Fixtures.validBusinessRegistrationResponse
  val validCompanyProfile: CompanyRegistrationProfile = CompanyRegistrationProfile("held", "txId")

  val validCurrentProfile: CurrentProfile = CurrentProfile(
    validBusinessProfile.registrationID,
    validCompanyProfile,
    validBusinessProfile.language,
    payeRegistrationSubmitted = false,
    incorpStatus = Some(IncorporationStatus.accepted)
  )

  "fetchAndStoreCurrentProfile" should {

    "Return a successful outcome after successfully storing a valid Business Registration response" in new Setup {
      when(mockBusinessRegistrationConnector.retrieveCurrentProfile(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future(validBusinessProfile))

      when(mockCompRegConnector.getCompanyRegistrationDetails(ArgumentMatchers.anyString())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(validCompanyProfile))

      when(mockIncorpInfoConnector.setupSubscription(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some(IncorporationStatus.accepted)))

      when(mockPAYERegConnector.getStatus(ArgumentMatchers.contains(validBusinessProfile.registrationID))(ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some(PAYEStatus.draft)))

      val cp: CurrentProfile = CurrentProfile(validBusinessProfile.registrationID, validCompanyProfile,
        validBusinessProfile.language, payeRegistrationSubmitted = false, Some(IncorporationStatus.accepted))

      when(mockSessionCacheService.save[CurrentProfile](ArgumentMatchers.any(), ArgumentMatchers.eq(cp))(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(cp))

      await(service.fetchAndStoreCurrentProfile) mustBe validCurrentProfile
    }

    "Return a successful outcome after nothing is returned from II subscription" in new Setup {
      when(mockBusinessRegistrationConnector.retrieveCurrentProfile(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future(validBusinessProfile))

      when(mockCompRegConnector.getCompanyRegistrationDetails(ArgumentMatchers.anyString())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(validCompanyProfile))

      when(mockIncorpInfoConnector.setupSubscription(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(None))

      when(mockPAYERegConnector.getStatus(ArgumentMatchers.contains(validBusinessProfile.registrationID))(ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some(PAYEStatus.draft)))

      val cp: CurrentProfile = CurrentProfile(validBusinessProfile.registrationID, validCompanyProfile,
        validBusinessProfile.language, payeRegistrationSubmitted = false, None)

      when(mockSessionCacheService.save[CurrentProfile](ArgumentMatchers.any(), ArgumentMatchers.eq(cp))(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(cp))

      await(service.fetchAndStoreCurrentProfile) mustBe validCurrentProfile.copy(incorpStatus = None)
    }

    "Return an unsuccessful outcome when there is no record in Business Registration" in new Setup {
      when(mockBusinessRegistrationConnector.retrieveCurrentProfile(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.failed(new NotFoundException("")))

      intercept[NotFoundException](await(service.fetchAndStoreCurrentProfile))
    }

    "Return an unsuccessful outcome when the user is not authorised for Business Registration" in new Setup {
      when(mockBusinessRegistrationConnector.retrieveCurrentProfile(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.failed(new ForbiddenException("")))

      intercept[ForbiddenException](await(service.fetchAndStoreCurrentProfile))
    }

    "Return an unsuccessful outcome when Business Registration returns an error response" in new Setup {
      when(mockBusinessRegistrationConnector.retrieveCurrentProfile(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.failed(new RuntimeException("")))

      intercept[RuntimeException](await(service.fetchAndStoreCurrentProfile))
    }
  }

  "regSubmitted" should {
    "return false when status is draft" in new Setup {
      service.regSubmitted(Some(PAYEStatus.draft)) mustBe false
    }

    "return false when status is invalid" in new Setup {
      service.regSubmitted(Some(PAYEStatus.invalid)) mustBe false
    }

    "return true when status is neither draft nor invalid" in new Setup {
      service.regSubmitted(Some(PAYEStatus.held)) mustBe true
      service.regSubmitted(Some(PAYEStatus.submitted)) mustBe true
      service.regSubmitted(Some(PAYEStatus.acknowledged)) mustBe true
      service.regSubmitted(Some(PAYEStatus.rejected)) mustBe true
      service.regSubmitted(Some(PAYEStatus.cancelled)) mustBe true
    }

    "return false when no status is returned" in new Setup {
      service.regSubmitted(None) mustBe false
    }
  }


  "updateCurrentProfileWithIncorpStatus" should {

    "update the incorporation status and return registration ID when CurrentProfile exists" in new Setup {
      val cp: CurrentProfile = CurrentProfile(validBusinessProfile.registrationID, validCompanyProfile,
        validBusinessProfile.language, payeRegistrationSubmitted = false, Some(IncorporationStatus.accepted))

      when(mockSessionCacheService.get[CurrentProfile](ArgumentMatchers.eq(CacheKeys.CurrentProfile.toString))(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some(cp)))

      when(mockSessionCacheService.save[CurrentProfile](ArgumentMatchers.any(),
        ArgumentMatchers.eq(cp.copy(incorpStatus = Some(IncorporationStatus.rejected))))(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(cp))

      val result: Option[String] =
        await(
          service.updateCurrentProfileWithIncorpStatus(
            txId = "testTxId",
            status = IncorporationStatus.rejected
          )
        )

      result mustBe Some(validCurrentProfile.registrationID)

      verify(mockSessionCacheService).save[CurrentProfile](
        CacheKeys.CurrentProfile.toString,
        validCurrentProfile.copy(
          incorpStatus = Some(IncorporationStatus.rejected)
        )
      )
    }

    "return None when CurrentProfile does not exist" in new Setup {

      when(mockSessionCacheService.get[CurrentProfile](ArgumentMatchers.eq(CacheKeys.CurrentProfile.toString))(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(None))

      val result: Option[String] =
        await(
          service.updateCurrentProfileWithIncorpStatus(
            txId = "testTxId",
            status = IncorporationStatus.rejected
          )
        )

      result mustBe None
    }
  }
}
