

struct Tartini : public Unit  {
	int n,k, size;  //n=size of FFT buffer window k = autocorrelation window overlap size= n+k for autocorrelation calculation via FFT
					//double freqPerBin;
	int blocklength;
	int fftSize;
	double rate;
	
	int nover2;
	int overlap;
    int overlapindex;

	scfft* scfft_fwd;
	scfft* scfft_inv;
	
	int m_bufWritePos;
	
	float* dataTemp;
	float * input; //for temporary storage of time window input during amortisation
	float * output; //for k lag results
	float* autocorrTime;
	float* autocorrFFT;
	
	float m_currfreq, m_hasfreq; //storing most recent result
	
	int m_amortisationstate;
};

extern "C" {  
	
	void Tartini_next(Tartini *unit, int inNumSamples);
	void Tartini_Ctor(Tartini* unit);
	void Tartini_Dtor(Tartini* unit);
}


