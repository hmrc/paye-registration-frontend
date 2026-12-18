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
import connectors._
import enums.{CacheKeys, IncorporationStatus, PAYEStatus}
import models.external.CurrentProfile
import play.api.mvc.Request
import uk.gov.hmrc.http.HeaderCarrier
import utils.{Logging, RegistrationAllowlist}

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class CurrentProfileService @Inject()(val businessRegistrationConnector: BusinessRegistrationConnector,
                                          val payeRegistrationConnector: PAYERegistrationConnector,
                                          val sessionCacheService: SessionCacheService,
                                          val companyRegistrationConnector: CompanyRegistrationConnector,
                                          val incorporationInformationConnector: IncorporationInformationConnector
                                         )(implicit val appConfig: AppConfig, implicit val ec: ExecutionContext) extends RegistrationAllowlist with Logging {

  def fetchAndStoreCurrentProfile(implicit hc: HeaderCarrier, request: Request[_]): Future[CurrentProfile] = {
    infoLog(s"[fetchAndStoreCurrentProfile] attempting to fetchAndStoreCurrentProfile")
    for {
      businessProfile <- businessRegistrationConnector.retrieveCurrentProfile
      companyProfile <- ifRegIdNotAllowlisted(businessProfile.registrationID) {
        companyRegistrationConnector.getCompanyRegistrationDetails(businessProfile.registrationID)
      }
      oRegStatus <- payeRegistrationConnector.getStatus(businessProfile.registrationID)
      submitted = regSubmitted(oRegStatus)
      incorpStatus <- incorporationInformationConnector.setupSubscription(companyProfile.transactionId, businessProfile.registrationID)
      currentProfile = CurrentProfile(businessProfile.registrationID, companyProfile, businessProfile.language, submitted, incorpStatus)
      _ <- sessionCacheService.save[CurrentProfile](CacheKeys.CurrentProfile.toString, currentProfile)
    } yield {
      currentProfile
    }
  }

  private[services] def regSubmitted(oRegStatus: Option[PAYEStatus.Value]): Boolean = {
    oRegStatus.exists {
      case PAYEStatus.draft | PAYEStatus.invalid => false
      case _ => true
    }
  }

  def updateCurrentProfileWithIncorpStatus(txId: String, status: IncorporationStatus.Value)(implicit hc: HeaderCarrier, request: Request[_]): Future[Option[String]] =
    for {
      currentProfile <- sessionCacheService.get[CurrentProfile](CacheKeys.CurrentProfile.toString)
      result <- currentProfile match {
        case Some(profile) =>
          val updatedProfile = profile.copy(incorpStatus = Some(status))
          sessionCacheService.save[CurrentProfile](CacheKeys.CurrentProfile.toString, updatedProfile)
            .map(_ => Some(updatedProfile.registrationID))
        case None =>
          Future.successful(None)
      }
    } yield result
}
