package com.example.ui.calculators.structure

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class StructureAnalyzerViewModel : ViewModel() {

    private val _smiles = MutableStateFlow("")
    val smiles: StateFlow<String> = _smiles.asStateFlow()

    private val _iupacName = MutableStateFlow("")
    val iupacName: StateFlow<String> = _iupacName.asStateFlow()

    private val _molecularWeight = MutableStateFlow("")
    val molecularWeight: StateFlow<String> = _molecularWeight.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var searchJob: Job? = null

    fun analyzeSmiles(newSmiles: String) {
        _smiles.value = newSmiles
        searchJob?.cancel()

        if (newSmiles.isBlank()) {
            _iupacName.value = ""
            _molecularWeight.value = ""
            _isLoading.value = false
            return
        }

        searchJob = viewModelScope.launch(Dispatchers.IO) {
            fetchPubChemData(newSmiles)
        }
    }

    private fun fetchPubChemData(smilesString: String) {
        _isLoading.value = true
        try {
            val encodedSmiles = URLEncoder.encode(smilesString, "UTF-8")
            val urlString = "https://pubchem.ncbi.nlm.nih.gov/rest/pug/compound/smiles/$encodedSmiles/property/IUPACName,MolecularWeight/JSON"
            val url = URL(urlString)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 5000
            connection.readTimeout = 5000

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(response)
                val propertyTable = json.optJSONObject("PropertyTable")
                val properties = propertyTable?.optJSONArray("Properties")
                
                if (properties != null && properties.length() > 0) {
                    val props = properties.getJSONObject(0)
                    val iupac = props.optString("IUPACName", "Unknown/Not Available")
                    val mw = props.optDouble("MolecularWeight", 0.0)
                    
                    _iupacName.value = iupac
                    _molecularWeight.value = if (mw > 0.0) "$mw g/mol" else "Unknown"
                } else {
                    _iupacName.value = "Not Found in PubChem"
                    _molecularWeight.value = ""
                }
            } else {
                _iupacName.value = "Compound Not Found (Check SMILES)"
                _molecularWeight.value = ""
            }
            connection.disconnect()
        } catch (e: Exception) {
            e.printStackTrace()
            _iupacName.value = "Error fetching data"
            _molecularWeight.value = ""
        } finally {
            _isLoading.value = false
        }
    }
}
