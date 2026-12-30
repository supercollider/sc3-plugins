TestTartini : UnitTest {

	test_defaultParams_apollo {
		this.runTest({Tartini.kr(SoundIn.ar(0))}, "apollo_defParams_tartini.data", ExampleFiles.apollo11)
	}

	test_t05n1024k768o256s03_apollo {
		this.runTest({Tartini.kr(SoundIn.ar(0), 0.5, 1024, 768, 256, 0.3)}, "apollo_t05n1024k768o256s03_tartini.data", ExampleFiles.apollo11)
	}

	test_defaultParams_sine_500Hz {
		this.runTest({Tartini.kr(SinOsc.ar(500, 0, 0.5))}, "sine500_defParams_tartini.data", nil, 2, 48000)
	}

	// test with added noise requires more tolerances, even when running repeatedly with FFTW
	test_defaultParams_sineSweepAndNoise {
		this.runTest({Tartini.kr(SinOsc.ar(Line.kr(400, 1000, 4), 0, -6.dbamp) + PinkNoise.ar(-32.dbamp))}, "sineSweepNoise_defParams_tartini.data", nil, 4, 48000, 0.1, 0.001)
	}

	test_defaultParams_sineSweep {
		this.runTest({Tartini.kr(SinOsc.ar(Line.kr(400, 1000, 4), 0, -6.dbamp))}, "sineSweep_defParams_tartini.data", nil, 4, 48000)
	}

	pathPrefix {
		^this.class.filenameSymbol.asString.dirname;
	}

	// testUgenFunc should return a Tartini Ugen
	// referenceFilePath - data file to compare against; relative to this class file!
	// inFilePath - sound file used for sound in (optional)
	// duration - override test duration; set automatically from the inFilePath if that's defined
	// sampleRate - override test sampleRate; set automatically from the inFilePath if that's defined
	// freqThreshold, confidenceThreshold - thresholds to trigger test pass/file when there's discrepancy from the reference file
	runTest {|testUgenFunc = ({Tartini.kr(SoundIn.ar(0))}), referenceFilePath, inFilePath, duration, sampleRate, freqThreshold = 0.001, confidenceThreshold = 0.00001|
		var resultBuf, sf, cond, dur, sr, numInCh, score;
		var testArr, testArrFlop, compareArr, compareArrFlop, avgFreqDiff, avgConfDiff;
		var numFreqDiffs, numConfDiff;
		var tempBufPath = PathName.tmp +/+ "tempBuf" ++ thisThread.seconds.hash ++ ".data";
		var oscPath = PathName.tmp +/+ "osc" ++ thisThread.seconds.hash ++ ".osc";
		referenceFilePath = this.pathPrefix +/+ referenceFilePath;
		// read input file if provided
		inFilePath !? {
			sf = SoundFile.openRead(inFilePath);
			dur = dur ?? {sf.duration};
			sr = sr ?? {sf.sampleRate};
			numInCh = sf.numChannels;
			sf.close;
		};
		dur = duration ? dur ? 1;
		sr = sampleRate ? sr ? 48000;
		// create a score and render
		score = Score([
			[0, (resultBuf = Buffer.new(nil, dur * sr / ServerOptions().blockSize, 2, 0, sr / ServerOptions().blockSize)).allocMsg],
			[0, [\d_recv, SynthDef(\tartiniAnalysis, {RecordBuf.kr(testUgenFunc.(), resultBuf)}).asBytes]],
			[0, Synth.basicNew(\tartiniAnalysis, nil, 1000).newMsg],
			[dur, resultBuf.writeMsg(tempBufPath, headerFormat: "wav", sampleFormat: "float")]
		]);
		cond = CondVar();
		score.recordNRT(oscPath, if(thisProcess.platform.name == \windows) {"NUL"} {"/dev/null"}, inFilePath, sampleRate: sr, options: ServerOptions().numInputBusChannels_(numInCh ? 0).numOutputBusChannels_(2).sampleRate_(sr), action: {cond.signalOne}); // need to have non-0 numOutputBusChannels
		// read reference file
		if(referenceFilePath.notNil and: {File.exists(referenceFilePath)}) {
			sf = SoundFile.openRead(referenceFilePath);
			compareArr = FloatArray.newClear(sf.numFrames * sf.numChannels);
			sf.readData(compareArr);
			sf.close;
		};
		cond.waitFor(10);
		// read results
		sf = SoundFile.openRead(tempBufPath);
		testArr = FloatArray.newClear(sf.numFrames * sf.numChannels);
		sf.readData(testArr);
		sf.close;
		// cleanup temp files
		File.delete(oscPath);
		File.delete(tempBufPath); // when creating new tests, comment this out to manually save files for later use as reference
		if(compareArr.notNil) {
			// format data
			testArrFlop = testArr.clump(2).flop;
			compareArrFlop = compareArr.clump(2).flop;
			// ~testArrFlop = testArrFlop;
			// ~compareArrFlop = compareArrFlop;
			numFreqDiffs = testArrFlop[0].select({|freq, inc| freq.absdif(compareArrFlop[0][inc]) > freqThreshold}).size;
			numConfDiff = testArrFlop[1].select({|val, inc| val.absdif(compareArrFlop[1][inc]) > confidenceThreshold}).size;
			avgFreqDiff = testArrFlop[0].absdif(compareArrFlop[0]).mean;
			avgConfDiff = testArrFlop[1].absdif(compareArrFlop[1]).mean;
			// assert
			this.assert(numFreqDiffs == 0, "Frequency measurement stays within % of the reference analysis; % samples (%\\%) above the threshold, mean difference % Hz".format(freqThreshold, numFreqDiffs, (numFreqDiffs/testArrFlop[0].size*100).round(0.1), avgFreqDiff));
			this.assert(numConfDiff == 0, "Confidence measurement stays within % of the reference analysis; % samples (%\\%) above the threshold, mean difference %".format(confidenceThreshold, numConfDiff, (numConfDiff/testArrFlop[1].size*100).round(0.1), avgConfDiff));
		} {
			this.assert(false, "reference data not provided");
		}
	}
}

/*
TestTartini.run
*/
