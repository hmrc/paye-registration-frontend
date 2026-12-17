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
import enums.{CacheKeys, DownstreamOutcome}
import helpers.{PayeComponentSpec, PayeFakedApp}
import models.api.{CompanyDetails => CompanyDetailsAPI}
import models.external.{CoHoCompanyDetailsModel, CompanyRegistrationProfile}
import models.view.{CompanyDetails => CompanyDetailsView, TradingName => TradingNameView}
import models.{Address, DigitalContactDetails}
import org.mockito.ArgumentMatchers
import org.mockito.Mockito._
import play.api.libs.json.Format
import play.api.mvc.{AnyContentAsEmpty, Request}
import play.api.test.FakeRequest
import uk.gov.hmrc.http.{HeaderCarrier, HttpResponse, UpstreamErrorResponse}
import uk.gov.hmrc.play.audit.http.connector.AuditResult

import scala.concurrent.{ExecutionContext, Future}

class CompanyDetailsServiceSpec extends PayeComponentSpec with PayeFakedApp {

  val returnHttpResponse: HttpResponse = HttpResponse(200, "")

  implicit val request: FakeRequest[_] = FakeRequest()

  def companyProfile(txId: String): CompanyRegistrationProfile = CompanyRegistrationProfile("held", txId)

  class Setup {
    val service: CompanyDetailsService = new CompanyDetailsService(
      payeRegConnector = mockPAYERegConnector,
      incorpInfoService = mockIncorpInfoService,
      dataCacheService = mockDataCacheService,
      compRegConnector = mockCompRegConnector,
      prepopService = mockPrepopulationService,
      auditService = mockAuditService
    ) {
      override implicit val appConfig: AppConfig = injAppConfig
      override implicit val ec: ExecutionContext = scala.concurrent.ExecutionContext.Implicits.global
    }
  }

  class NoCompanyDetailsMockedSetup {
    val service: CompanyDetailsService = new CompanyDetailsService(
      payeRegConnector = mockPAYERegConnector,
      incorpInfoService = mockIncorpInfoService,
      dataCacheService = mockDataCacheService,
      compRegConnector = mockCompRegConnector,
      prepopService = mockPrepopulationService,
      auditService = mockAuditService
    ){
      override implicit val appConfig: AppConfig = injAppConfig
      override implicit val ec: ExecutionContext = scala.concurrent.ExecutionContext.Implicits.global

      override def getCompanyDetails(regId: String, txId: String)(implicit hc: HeaderCarrier, request: Request[_]): Future[CompanyDetailsView] = {
        Future.successful(CompanyDetailsView("test compay name", None, Fixtures.validROAddress, None, None))
      }

      override def saveCompanyDetails(detailsView: CompanyDetailsView, regId: String)(implicit hc: HeaderCarrier, request: Request[_]): Future[DownstreamOutcome.Value] = {
        Future.successful(DownstreamOutcome.Failure)
      }
    }
  }

  class CompanyDetailsMockedSetup {
    val service: CompanyDetailsService = new CompanyDetailsService(
      payeRegConnector = mockPAYERegConnector,
      incorpInfoService = mockIncorpInfoService,
      dataCacheService = mockDataCacheService,
      compRegConnector = mockCompRegConnector,
      prepopService = mockPrepopulationService,
      auditService = mockAuditService
    ) {
      override implicit val appConfig: AppConfig = injAppConfig
      override implicit val ec: ExecutionContext = scala.concurrent.ExecutionContext.Implicits.global


      override def getCompanyDetails(regId: String, txId: String)(implicit hc: HeaderCarrier, request: Request[_]): Future[CompanyDetailsView] = {
        Future.successful(Fixtures.validCompanyDetailsViewModel)
      }

      override def saveCompanyDetails(detailsView: CompanyDetailsView, regId: String)(implicit hc: HeaderCarrier, request: Request[_]): Future[DownstreamOutcome.Value] = {
        Future.successful(DownstreamOutcome.Success)
      }
    }
  }

  class APIConverterMockedSetup {
    val service: CompanyDetailsService = new CompanyDetailsService(
      payeRegConnector = mockPAYERegConnector,
      incorpInfoService = mockIncorpInfoService,
      dataCacheService = mockDataCacheService,
      compRegConnector = mockCompRegConnector,
      prepopService = mockPrepopService,
      auditService = mockAuditService
    ) {
      override implicit val appConfig: AppConfig = injAppConfig
      override implicit val ec: ExecutionContext = scala.concurrent.ExecutionContext.Implicits.global


      override def apiToView(apiModel: CompanyDetailsAPI): CompanyDetailsView = {
        Fixtures.validCompanyDetailsViewModel
      }
    }
  }

  "Calling apiToView" should {
    "correctly produce a view model from a Company Details API model with a completed trading name" in new Setup {
      val tstModelAPI: CompanyDetailsAPI = CompanyDetailsAPI(
        "Comp name",
        Some("trading name"),
        Address("14 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        Address("15 St Test Avenue", "Testpool", Some("TestUponAvon"), Some("Nowhereshire"), Some("LE1 1ST"), Some("UK")),
        DigitalContactDetails(Some("test@email.com"), Some("1234567890"), Some("0987654321"))
      )
      val tstModelView: CompanyDetailsView = CompanyDetailsView(
        "Comp name",
        Some(TradingNameView(
          differentName = true,
          tradingName = Some("trading name")
        )),
        Address("14 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        Some(Address("15 St Test Avenue", "Testpool", Some("TestUponAvon"), Some("Nowhereshire"), Some("LE1 1ST"), Some("UK"))),
        Some(DigitalContactDetails(Some("test@email.com"), Some("1234567890"), Some("0987654321")))
      )
      service.apiToView(tstModelAPI) mustBe tstModelView
    }

    "correctly produce a view model from a Company Details API model without a completed trading name" in new Setup {
      val tstModelAPI: CompanyDetailsAPI = CompanyDetailsAPI(
        "Comp name",
        None,
        Address("14 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        Address("15 St Test Avenue", "Testpool", Some("TestUponAvon"), Some("Nowhereshire"), Some("LE1 1ST"), Some("UK")),
        DigitalContactDetails(Some("test@email.com"), Some("1234567890"), Some("0987654321"))
      )
      val tstModelView: CompanyDetailsView = CompanyDetailsView(
        "Comp name",
        Some(TradingNameView(
          differentName = false,
          tradingName = None
        )),
        Address("14 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        Some(Address("15 St Test Avenue", "Testpool", Some("TestUponAvon"), Some("Nowhereshire"), Some("LE1 1ST"), Some("UK"))),
        Some(DigitalContactDetails(Some("test@email.com"), Some("1234567890"), Some("0987654321")))
      )
      service.apiToView(tstModelAPI) mustBe tstModelView
    }
  }

  "Calling viewToAPI" should {
    "correctly produce a Company Details API model from a completed view model" in new Setup {
      val tstModelAPI: CompanyDetailsAPI = CompanyDetailsAPI(
        "Comp name",
        Some("trading name"),
        Address("14 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        Address("15 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        DigitalContactDetails(Some("test@email.com"), Some("1234567890"), Some("0987654321"))
      )
      val tstModelView: CompanyDetailsView = CompanyDetailsView(
        "Comp name",
        Some(TradingNameView(
          differentName = true,
          tradingName = Some("trading name")
        )),
        Address("14 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        Some(Address("15 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK"))),
        Some(DigitalContactDetails(Some("test@email.com"), Some("1234567890"), Some("0987654321")))
      )
      service.viewToAPI(tstModelView) mustBe Right(tstModelAPI)
    }

    "correctly produce a Company Details API model from a completed view model with 'trade under different name - no'" in new Setup {
      val tstModelAPI: CompanyDetailsAPI = CompanyDetailsAPI(
        "Comp name",
        None,
        Address("14 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        Address("15 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        DigitalContactDetails(Some("test@email.com"), Some("1234567890"), Some("0987654321"))
      )
      val tstModelView: CompanyDetailsView = CompanyDetailsView(
        "Comp name",
        Some(TradingNameView(
          differentName = false,
          tradingName = Some("trading name")
        )),
        Address("14 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        Some(Address("15 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK"))),
        Some(DigitalContactDetails(Some("test@email.com"), Some("1234567890"), Some("0987654321")))
      )
      service.viewToAPI(tstModelView) mustBe Right(tstModelAPI)
    }

    "return the original view model when tradingName has not been completed" in new Setup {
      val tstModelView: CompanyDetailsView = CompanyDetailsView(
        "Comp name",
        None,
        Address("14 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        Some(Address("15 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK"))),
        Some(DigitalContactDetails(Some("test@paye.co.uk"), None, None))
      )
      service.viewToAPI(tstModelView) mustBe Left(tstModelView)
    }

    "return the original view model when business contact details has not been completed" in new Setup {
      val tstModelView: CompanyDetailsView = CompanyDetailsView(
        "Comp name",
        Some(TradingNameView(
          differentName = false,
          tradingName = Some("trading name")
        )),
        Address("14 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        Some(Address("15 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK"))),
        None
      )
      service.viewToAPI(tstModelView) mustBe Left(tstModelView)
    }

    "return the original view model when PPOB Address has not been completed" in new Setup {
      val tstModelView: CompanyDetailsView = CompanyDetailsView(
        "Comp name",
        Some(TradingNameView(
          differentName = false,
          tradingName = Some("trading name")
        )),
        Address("14 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        None,
        Some(DigitalContactDetails(Some("test@paye.co.uk"), None, None))
      )
      service.viewToAPI(tstModelView) mustBe Left(tstModelView)
    }
  }

  "Calling getCompanyDetails" should {
    "return the correct View response when Company Details are returned from data cache" in new APIConverterMockedSetup {
      when(mockDataCacheService.fetchForm(ArgumentMatchers.contains("12345"),
        ArgumentMatchers.contains(CacheKeys.CompanyDetails.toString))
      (ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any[Format[CompanyDetailsView]]()))
        .thenReturn(Future.successful(Some(Fixtures.validCompanyDetailsViewModel)))

      await(service.getCompanyDetails("12345", CacheKeys.CompanyDetails.toString)) mustBe Fixtures.validCompanyDetailsViewModel
    }

    "return the correct View response when Company Details are returned from the connector" in new APIConverterMockedSetup {
      when(mockDataCacheService.fetchForm(ArgumentMatchers.contains("54321"),
        ArgumentMatchers.contains(CacheKeys.CompanyDetails.toString))(ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any[Format[CompanyDetailsView]]()))
        .thenReturn(Future.successful(None))

      when(mockPAYERegConnector.getCompanyDetails(ArgumentMatchers.contains("54321"))(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some(Fixtures.validCompanyDetailsAPI)))

      when(mockDataCacheService.saveForm[CompanyDetailsView](ArgumentMatchers.contains("54321"),ArgumentMatchers.contains(CacheKeys.CompanyDetails.toString),
        ArgumentMatchers.any())(ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any[Format[CompanyDetailsView]]()))
        .thenReturn(Future.successful(Fixtures.blankCacheItem))

      await(service.getCompanyDetails("54321", CacheKeys.CompanyDetails.toString)) mustBe Fixtures.validCompanyDetailsViewModel
    }

    "return a default View model with company name and RO Address when no Company Details are returned from the connector" in new Setup {
      val tstROAddress: Address = Address("addrLine1", "addrLine2", None, None, Some("TE9 9ST"))
      val tstCompanyDetailsModel: CoHoCompanyDetailsModel = CoHoCompanyDetailsModel(
        companyName = "tstCompanyName",
        roAddress = tstROAddress
      )

      val tstDigitalContactDetails: DigitalContactDetails = DigitalContactDetails(
        email = Some("test@email.uk"),
        mobileNumber = None,
        phoneNumber = None
      )

      when(mockDataCacheService.fetchForm(ArgumentMatchers.contains("54321"),
        ArgumentMatchers.contains(CacheKeys.CompanyDetails.toString))(ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any[Format[CompanyDetailsView]]()))
        .thenReturn(Future.successful(None))

      when(mockPAYERegConnector.getCompanyDetails(ArgumentMatchers.contains("54321"))(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(None))

      when(mockIncorpInfoService.getCompanyDetails(ArgumentMatchers.anyString(), ArgumentMatchers.anyString())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(tstCompanyDetailsModel))

      when(mockPrepopulationService.getBusinessContactDetails(ArgumentMatchers.anyString())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some(tstDigitalContactDetails)))

      when(mockDataCacheService.saveForm[CompanyDetailsView](ArgumentMatchers.any, ArgumentMatchers.contains(CacheKeys.CompanyDetails.toString),
        ArgumentMatchers.any())(ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any[Format[CompanyDetailsView]]()))
        .thenReturn(Future.successful(Fixtures.blankCacheItem))

      when(mockCompRegConnector.getCompanyRegistrationDetails(ArgumentMatchers.contains("54321"))(ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any()))
        .thenReturn(Future.successful(companyProfile("txId")))

      await(service.getCompanyDetails("54321", "txId")) mustBe CompanyDetailsView("tstCompanyName", None, tstROAddress, None, Some(tstDigitalContactDetails))
    }

    "throw an UpstreamErrorResponse when a 403 response is returned from the connector" in new Setup {
      when(mockDataCacheService.fetchForm(ArgumentMatchers.contains("54321"),
        ArgumentMatchers.contains(CacheKeys.CompanyDetails.toString))(ArgumentMatchers.any[HeaderCarrier](),
        ArgumentMatchers.any[Format[CompanyDetailsView]]()))
        .thenReturn(Future.successful(None))

      when(mockPAYERegConnector.getCompanyDetails(ArgumentMatchers.contains("54321"))(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.failed(UpstreamErrorResponse("403", 403, 403)))

      an[UpstreamErrorResponse] mustBe thrownBy(await(service.getCompanyDetails("54321", "txId")))
    }

    "throw an Exception when `an unexpected response is returned from the connector" in new Setup {
      when(mockPAYERegConnector.getCompanyDetails(ArgumentMatchers.contains("54321"))(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.failed(new ArrayIndexOutOfBoundsException))

      an[Exception] mustBe thrownBy(await(service.getCompanyDetails("54321", "txId")))
    }
  }

  "calling withLatestCompanyDetails" should {
    "return an up to date Company Details with Incorporation Information data" in new Setup {
      val defaultCompanyDetails: CompanyDetailsView = CompanyDetailsView("test Name", None, Fixtures.validAddress, None, None)
      val expectedCompanyDetails: CompanyDetailsView = CompanyDetailsView(Fixtures.validCoHoCompanyDetailsResponse.companyName, None, Fixtures.validCoHoCompanyDetailsResponse.roAddress, None, None)

      when(mockIncorpInfoService.getCompanyDetails(ArgumentMatchers.any(), ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Fixtures.validCoHoCompanyDetailsResponse))

      when(mockDataCacheService.fetchForm[CompanyDetailsView](ArgumentMatchers.any(), ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some(defaultCompanyDetails)))

      when(mockDataCacheService.saveForm[CompanyDetailsView](ArgumentMatchers.any(), ArgumentMatchers.any(),
        ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Fixtures.blankCacheItem))

      val result: CompanyDetailsView = await(service.withLatestCompanyDetails("testRegId", "testTxId"))
      result mustBe expectedCompanyDetails
    }

    "return a default Company Details from Company Details service if Incorporation Information returns an error" in new Setup {
      val defaultCompanyDetails: CompanyDetailsView = CompanyDetailsView("test Name", None, Fixtures.validAddress, None, None)

      when(mockIncorpInfoService.getCompanyDetails(ArgumentMatchers.any(), ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.failed(new Exception))

      when(mockDataCacheService.fetchForm[CompanyDetailsView](ArgumentMatchers.any(), ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some(defaultCompanyDetails)))

      when(mockDataCacheService.saveForm[CompanyDetailsView](ArgumentMatchers.any(), ArgumentMatchers.any(),
        ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Fixtures.blankCacheItem))

      val result: CompanyDetailsView = await(service.withLatestCompanyDetails("testRegId", "testTxId"))
      result mustBe defaultCompanyDetails
    }
  }
  "Calling getTradingNamePrepop" should {
    "return Some of pre pop trading name if trading name model is None" in new Setup {
      when(mockPrepopulationService.getTradingName(ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some("foo bar wizz")))

      await(service.getTradingNamePrepop("12345", None)) mustBe Some("foo bar wizz")
    }
    "return None as the trading name model = Some of true" in new Setup {
      await(service.getTradingNamePrepop("12345", Some(TradingNameView(differentName = true, Some("foo"))))) mustBe None
    }
    "return Some of pre pop trading name as the trading name model = Some of false" in new Setup {
      when(mockPrepopulationService.getTradingName(ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(Some("foo bar wizz")))

      await(service.getTradingNamePrepop("12345", Some(TradingNameView(differentName = false, None)))) mustBe Some("foo bar wizz")
    }
    "return None if prep pop returns nothing and trading name model = None" in new Setup {
      when(mockPrepopulationService.getTradingName(ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(None))

      await(service.getTradingNamePrepop("12345", None)) mustBe None
    }
  }

  "Calling saveCompanyDetails" should {
    "return a success response when the upsert completes successfully" in new Setup {
      when(mockPAYERegConnector.upsertCompanyDetails(ArgumentMatchers.contains("54321"), ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Fixtures.validCompanyDetailsAPI))

      when(mockDataCacheService.clearCache(ArgumentMatchers.anyString())(ArgumentMatchers.any[HeaderCarrier]()))
        .thenReturn(Future.successful(returnHttpResponse))

      await(service.saveCompanyDetails(Fixtures.validCompanyDetailsViewModel, "54321")) mustBe DownstreamOutcome.Success
    }

    "return a success response when the cache save completes successfully" in new Setup {
      val incompleteCompanyDetailsViewModel: CompanyDetailsView = CompanyDetailsView(
        "Tst Company Name",
        None,
        Address("14 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK")),
        Some(Address("15 St Test Walk", "Testley", Some("Testford"), Some("Testshire"), Some("TE1 1ST"), Some("UK"))),
        Some(DigitalContactDetails(Some("test@paye.co.uk"), None, None))
      )

      when(mockDataCacheService.saveForm[CompanyDetailsView](ArgumentMatchers.anyString(), ArgumentMatchers.contains(CacheKeys.CompanyDetails.toString),
        ArgumentMatchers.any())(ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any[Format[CompanyDetailsView]]()))
        .thenReturn(Future.successful(Fixtures.blankCacheItem))

      await(service.saveCompanyDetails(incompleteCompanyDetailsViewModel, "54321")) mustBe DownstreamOutcome.Success
    }
  }

  "Calling submitTradingName" should {
    "return a success response when submit is completed successfully" in new CompanyDetailsMockedSetup {
      when(mockPrepopulationService.saveTradingName(ArgumentMatchers.any(), ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(""))
      await(service.submitTradingName(Fixtures.validTradingNameViewModel, "54322", "txId")) mustBe DownstreamOutcome.Success
    }

    "return a success response when submit is completed successfully but user selected false so prepop was not called" in new CompanyDetailsMockedSetup {
      await(service.submitTradingName(TradingNameView(differentName = false, None), "54322", "txId")) mustBe DownstreamOutcome.Success
    }

    "return a failure response when submit is not completed successfully" in new NoCompanyDetailsMockedSetup {
      when(mockPrepopulationService.saveTradingName(ArgumentMatchers.any(), ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(Future.successful(""))
      await(service.submitTradingName(Fixtures.validTradingNameViewModel, "543222", "txId")) mustBe DownstreamOutcome.Failure
    }
  }

  "Calling getPPOBPageAddresses" should {
    def viewModel(roAddr: Address, ppobAddr: Option[Address]): CompanyDetailsView = {
      CompanyDetailsView(
        companyName = "unimportant",
        tradingName = None,
        roAddress = roAddr,
        ppobAddress = ppobAddr,
        businessContactDetails = None
      )
    }

    "return a single RO Address when there is no PPOOB Address" in new Setup {
      val roAddr: Address = Address("line1", "line2", None, None, Some("postcode"), None)

      def model: CompanyDetailsView = viewModel(roAddr, None)

      service.getPPOBPageAddresses(model) mustBe Map("ro" -> roAddr)
    }

    "return a single PPOB Address when the RO Address and PPOB Address are the same" in new Setup {
      val roAddr: Address = Address("line1", "line2", None, None, Some("postcode"), None)

      def model: CompanyDetailsView = viewModel(roAddr, Some(roAddr))

      service.getPPOBPageAddresses(model) mustBe Map("ppob" -> roAddr)
    }

    "return an RO Address and PPOB Address when the RO Address and PPOB Address are different" in new Setup {
      val roAddr: Address = Address("line1", "line2", None, None, Some("postcode"), None)
      val ppobAddr: Address = Address("lineA", "lineB", None, None, Some("postKode"), None)

      def model: CompanyDetailsView = viewModel(roAddr, Some(ppobAddr))

      service.getPPOBPageAddresses(model) mustBe Map("ro" -> roAddr, "ppob" -> ppobAddr)
    }
  }

  "Calling copyROAddrToPPOBAddr" should {
    "return a success response when copied successfully" in new CompanyDetailsMockedSetup {
      await(service.copyROAddrToPPOBAddr("54322", "txId")) mustBe DownstreamOutcome.Success
    }

    "return a failure response when copy is not completed successfully" in new NoCompanyDetailsMockedSetup {
      await(service.copyROAddrToPPOBAddr("54322", "txId")) mustBe DownstreamOutcome.Failure
    }
  }

  "Calling submitPPOBAddr" should {
    "return a success response when submit is completed successfully" in new CompanyDetailsMockedSetup {
      await(service.submitPPOBAddr(Fixtures.validAddress, "54322", "txId")) mustBe DownstreamOutcome.Success
    }

    "return a failure response when submit is not completed successfully" in new NoCompanyDetailsMockedSetup {
      await(service.submitPPOBAddr(Fixtures.validAddress, "54322", "txId")) mustBe DownstreamOutcome.Failure
    }
  }

  "Calling submitBusinessContact" should {
    "return a success response when submit is completed successfully" in new CompanyDetailsMockedSetup {
      when(mockAuditService.auditBusinessContactDetails(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any[ExecutionContext]))
        .thenReturn(Future.successful(AuditResult.Success))

      implicit val request: FakeRequest[AnyContentAsEmpty.type] = FakeRequest()

      await(service.submitBusinessContact(Fixtures.validBusinessContactModel, "54322", "txId")) mustBe DownstreamOutcome.Success
    }

    "return a failure response when submit is not completed successfully" in new NoCompanyDetailsMockedSetup {

      implicit val request: FakeRequest[AnyContentAsEmpty.type] = FakeRequest()
      await(service.submitBusinessContact(Fixtures.validBusinessContactModel, "54322", "txId")) mustBe DownstreamOutcome.Failure
    }
  }
}
