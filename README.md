# paye-registration-frontend
Source code for the PAYE Registration frontend microservice, part of the SCRS journey.

g## Running the Application
In order to run the microservice, you must have SBT installed. You should then be able to start the application using: 

`sm2 --start SCRS_ALL --workers 5`

(Use as many workers as your machine can handle, default is 2)

`sm2 --stop PAYE_REG_FE`

`sbt run`

In auth wizard use [http://localhost:9970/register-your-company](http://localhost:9970/register-your-company) and select Oganisation for affinity.

You will need to contact Telford Guardian Team for help with the journey.

To run the tests for the application, you can run: ```sbt test it/test``` 

or ```sbt coverage test it/test coverageReport```

###  License
This code is open source software licensed under the [Apache 2.0 License]("http://www.apache.org/licenses/LICENSE-2.0.html")