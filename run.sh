#!/usr/bin/env bash

sbt "run -Dfeature.userResearchBanner=true -Dapplication.router=testOnlyDoNotUseInAppConf.Routes"