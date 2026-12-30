TestTartini : UnitTest {

	test_defaultDetection {
		var resultBuf, sf, cond, dur, sr, numInCh, score;
		var testArr, testArrFlop, compareArr, compareArrFlop, avgFreqDiff, avgConfDiff;
		var freqThreshold = 0.001; // vDSP and FFTW implementations stay within 0.001
		var confidenceThreshold = 0.000001; // vDSP and FFTW implementations stay within 0.000001
		var numFreqDiffs, numConfDiff;
		var inPath = ExampleFiles.apollo11;
		var refPath = this.class.filenameSymbol.asString.dirname +/+ "apollo_default_params_analysis.data";
		var tempBufPath = Platform.defaultTempDir +/+ "tempBuf" ++ thisThread.seconds.hash ++ ".data";
		var oscPath = Platform.defaultTempDir +/+ "osc" ++ thisThread.seconds.hash ++ ".osc";
		// read data
		sf = SoundFile.openRead(refPath);
		compareArr = FloatArray.newClear(sf.numFrames * sf.numChannels);
		sf.readData(compareArr);
		sf.close;
		sf = SoundFile.openRead(inPath);
		dur = sf.duration;
		sr = sf.sampleRate;
		numInCh = sf.numChannels;
		sf.close;
		// create a score and render
		score = Score([
			[0, (resultBuf = Buffer.new(nil, dur * sr / ServerOptions().blockSize, 2, 0, sr / ServerOptions().blockSize)).allocMsg],
			[0, [\d_recv, SynthDef(\tartiniAnalysis, {RecordBuf.kr(Tartini.kr(SoundIn.ar(0)), resultBuf)}).asBytes]],
			[0, Synth.basicNew(\tartiniAnalysis, nil, 1000).newMsg],
			[dur, resultBuf.writeMsg(tempBufPath, headerFormat: "wav", sampleFormat: "float")]
		]);
		cond = CondVar();
		score.recordNRT(oscPath, if(thisProcess.platform.name == \windows) {"NUL"} {"/dev/null"}, inPath, sampleRate: sr, options: ServerOptions().numInputBusChannels_(numInCh).numOutputBusChannels_(2).sampleRate_(sr), action: {cond.signalOne}); // need to have non-0 numOutputBusChannels
		cond.waitFor(10);
		// read results
		sf = SoundFile.openRead(tempBufPath);
		testArr = FloatArray.newClear(sf.numFrames * sf.numChannels);
		sf.readData(testArr);
		sf.close;
		// cleanup temp files
		File.delete(oscPath);
		File.delete(tempBufPath);
		// format data
		testArrFlop = testArr.clump(2).flop;
		compareArrFlop = compareArr.clump(2).flop;
		numFreqDiffs = testArrFlop[0].select({|freq, inc| freq.absdif(compareArrFlop[0][inc]) > freqThreshold}).size;
		numConfDiff = testArrFlop[1].select({|val, inc| val.absdif(compareArrFlop[1][inc]) > confidenceThreshold}).size;
		avgFreqDiff = testArrFlop[0].absdif(compareArrFlop[0]).mean;
		avgConfDiff = testArrFlop[1].absdif(compareArrFlop[1]).mean;
		// assert
		this.assert(numFreqDiffs == 0, "Frequency measurement stays within % of the reference analysis; % samples (%\\%) above the threshold, mean difference % Hz".format(freqThreshold, numFreqDiffs, (numFreqDiffs/testArrFlop[0].size*100).round(0.1), avgFreqDiff));
		this.assert(numConfDiff == 0, "Confidence measurement stays within % of the reference analysis; % samples (%\\%) above the threshold, mean difference %".format(confidenceThreshold, numConfDiff, (numConfDiff/testArrFlop[1].size*100).round(0.1), avgConfDiff));
	}
}

/*
TestTartini.run
*/
