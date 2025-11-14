import json
import pickle
import pandas as pd
import plotly.express as px
import streamlit as st

st.set_page_config(page_title="🎬 Movie Genre Profit Analyzer", layout="wide", page_icon="🎬")

st.markdown("<h1 style='text-align:center;'>🎬 Movie Genre Profit Analyzer</h1>", unsafe_allow_html=True)
st.caption("Upload the movie profit dataset or the aggregated output file.")

# File Upload
uploaded = st.file_uploader("Upload movies.csv or aggregated_output.csv or aggregated_output.pkl", type=["csv", "pkl"])

df = None
top_genre = None
top_total = None

if uploaded is not None:
    name = uploaded.name.lower()
    
    # Load file as dataframe when CSV
    if name.endswith(".csv"):
        df = pd.read_csv(uploaded)

        # Case 1: Raw movie dataset → aggregate it
        if {"Title", "Genre", "Profit"}.issubset(df.columns):
            df = df.groupby("Genre", as_index=False)["Profit"].sum()
            df = df.rename(columns={"Profit": "Total_Profit"})

        # Case 2: Already aggregated output
        elif {"Genre", "Total_Profit"}.issubset(df.columns):
            pass

        else:
            st.error("❌ CSV format not recognized. Expected columns like: Title, Genre, Profit")
            st.stop()

        top_row = df.loc[df["Total_Profit"].idxmax()]
        top_genre = top_row["Genre"]
        top_total = top_row["Total_Profit"]

    # Load PKL (JSON-like output from Java)
    elif name.endswith(".pkl"):
        try:
            data = json.load(uploaded)
        except:
            uploaded.seek(0)
            data = pickle.load(uploaded)

        df = pd.DataFrame({k: v for k, v in data.items() if k not in ["Top_Genre", "Top_Genre_Total"]}.items(),
                          columns=["Genre", "Total_Profit"])
        top_genre = data.get("Top_Genre")
        top_total = data.get("Top_Genre_Total")


# Display Results
if df is not None:
    st.subheader("📊 Aggregated Profit by Movie Genre")
    st.dataframe(df, use_container_width=True)

    # Highlight the most profitable genre in gold
    colors = ["#ffb300" if g == top_genre else "#1f77b4" for g in df["Genre"]]

    fig = px.bar(df, x="Genre", y="Total_Profit", text="Total_Profit", color=df["Genre"],
                 color_discrete_sequence=colors)
    fig.update_traces(textposition="outside")
    fig.update_layout(showlegend=False)

    st.plotly_chart(fig, use_container_width=True)

    st.success(f"🏆 Most Profitable Genre: **{top_genre}** with total profit **₹{top_total:,.2f}**")

else:
    st.info("⬆️ Upload a file to get started.")
