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
import connectors.PAYERegistrationConnector
import enums.{CacheKeys, DownstreamOutcome}
import models.api.Director
import models.view.{Directors, Ninos, UserEnteredNino}
import play.api.libs.json.OFormat
import play.api.mvc.Request
import uk.gov.hmrc.http.HeaderCarrier
import utils.RegistrationAllowlist

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class DirectorDetailsService @Inject()(val payeRegConnector: PAYERegistrationConnector,
                                           val incorpInfoService: IncorporationInformationService,
                                       val dataCacheService: DataCacheService
                                          )(implicit val appConfig: AppConfig, implicit val ec: ExecutionContext) extends RegistrationAllowlist {

  implicit val formatRecordSet: OFormat[Directors] = Directors.directorMappingFormat

  private[services] def ninosToDirectorsMap(details: Directors, ninos: Ninos): Map[String, Director] = {
    details.directorMapping.map {
      case (k, v) => k -> v.copy(nino = ninos.ninoMapping.filter(_.id == k).map(_.nino).head)
    }
  }

  private[services] def apiToView(apiData: Seq[Director]): Directors =
    Directors(directorMapping = (apiData.indices.map(_.toString) zip apiData).toMap)

  private[services] def viewToAPI(viewData: Directors): Either[Directors, Seq[Director]] = viewData match {
    case Directors(map) if map.nonEmpty => Right(map.values.toList)
    case _ => Left(viewData)
  }


  private def saveToS4L(viewData: Directors, regId: String)(implicit hc: HeaderCarrier, request: Request[_]): Future[Directors] = {
    dataCacheService.saveForm[Directors](regId, CacheKeys.DirectorDetails.toString, viewData).map(_ => viewData)
  }

  def getDirectorDetails(regId: String, transactionId: String)(implicit hc: HeaderCarrier, request: Request[_]): Future[Directors] = {
    for {
      iiDirectors <- incorpInfoService.getDirectorDetails(txId = transactionId, regId)
      backendDirectors <- dataCacheService.fetchForm(regId, CacheKeys.DirectorDetails.toString) flatMap {
        case Some(dirs) => Future.successful(dirs)
        case None => for {
          regResponse <- ifRegIdNotAllowlisted(regId) {
            payeRegConnector.getDirectors(regId)
          }
        } yield {
          apiToView(regResponse)
        }
      }
      directors = if (directorsNotChanged(iiDirectors, backendDirectors)) backendDirectors else iiDirectors
      _ <- saveToS4L(directors, regId)
    } yield {
      directors
    }
  }

  private[services] def saveDirectorDetails(viewModel: Directors, regId: String)(implicit hc: HeaderCarrier, request: Request[_]): Future[DownstreamOutcome.Value] = {
    viewToAPI(viewModel) fold(
      incompleteView =>
        saveToS4L(incompleteView, regId) map { _ => DownstreamOutcome.Success },
      completeAPI =>
        for {
          details <- payeRegConnector.upsertDirectors(regId, completeAPI)
          clearData <- dataCacheService.clearCache(regId)
        } yield DownstreamOutcome.Success
    )
  }


  def createDisplayNamesMap(directors: Directors): Map[String, String] = {
    directors.directorMapping.map {
      case (k, v) => (k, List(v.name.title, v.name.forename, v.name.otherForenames, v.name.surname).flatten.mkString(" "))
    }
  }


  def directorsNotChanged(iiDirectors: Directors, backendDirectors: Directors): Boolean = {
    val numberOfDirectorsAreTheSame = iiDirectors.directorMapping.seq.size == backendDirectors.directorMapping.seq.size

    ! {
      if (numberOfDirectorsAreTheSame) {
        iiDirectors.directorMapping.values.map { ii =>
          backendDirectors.directorMapping.values.exists(_.name == ii.name)
        }.toList
      } else {
        List(false)
      }
    }.contains(false)
  }


  def createDirectorNinos(directors: Directors): Ninos = {
    Ninos((0 until directors.directorMapping.size).map {
      index =>
        UserEnteredNino(
          index.toString,
          directors.directorMapping.get(index.toString).flatMap(_.nino)
        )
    }.toList)
  }

  def submitNinos(ninos: Ninos, regId: String, transactionId: String)(implicit hc: HeaderCarrier, request: Request[_]): Future[DownstreamOutcome.Value] = {
    for {
      details <- getDirectorDetails(regId, transactionId)
      outcome <- saveDirectorDetails(details.copy(directorMapping = ninosToDirectorsMap(details, ninos)), regId)
    } yield outcome
  }
}
